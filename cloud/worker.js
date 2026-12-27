// Tatatasta Sync-API (Cloudflare Worker)
// Datenschutz-Design (siehe docs/ANFORDERUNGEN.md):
// - B8: Ende-zu-Ende-verschlüsselt. Der Server speichert nur Chiffrat (base64).
// - D12: pseudonyme user_id (UUID), kein Klarname/E-Mail.
// - B5: Auth über anonyme ID + Passphrase; die Passphrase verlässt das Gerät nie.
//   Der Server sieht nur einen Verifier (SHA-256(salt + user_id + passphrase)).
// - C11: JWT (HS256, secret via `wrangler secret put JWT_SECRET`), kurze Laufzeit.
// - B7-Hinweis: Häufigkeits-Merge passiert clientseitig, da der Server nur Chiffrat sieht.

const JWT_TTL_SECONDS = 15 * 60; // C11: kurze Laufzeit

function jsonResponse(body, status = 200) {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

function base64UrlEncode(buffer) {
  const bytes = new Uint8Array(buffer);
  let binary = "";
  for (const b of bytes) binary += String.fromCharCode(b);
  return btoa(binary).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

function base64UrlDecode(str) {
  const padded = str.replace(/-/g, "+").replace(/_/g, "/") + "=".repeat((4 - (str.length % 4)) % 4);
  const binary = atob(padded);
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i);
  return bytes.buffer;
}

async function sha256Hex(text) {
  const digest = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(text));
  return [...new Uint8Array(digest)].map((b) => b.toString(16).padStart(2, "0")).join("");
}

async function signJWT(payload, secret) {
  const header = base64UrlEncode(new TextEncoder().encode(JSON.stringify({ alg: "HS256", typ: "JWT" })));
  const body = base64UrlEncode(new TextEncoder().encode(JSON.stringify(payload)));
  const data = `${header}.${body}`;
  const key = await crypto.subtle.importKey(
    "raw",
    new TextEncoder().encode(secret),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"]
  );
  const signature = await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(data));
  return `${data}.${base64UrlEncode(signature)}`;
}

async function verifyJWT(token, secret) {
  const parts = token.split(".");
  if (parts.length !== 3) return null;
  const [header, body, signature] = parts;
  const key = await crypto.subtle.importKey(
    "raw",
    new TextEncoder().encode(secret),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["verify"]
  );
  const valid = await crypto.subtle.verify(
    "HMAC",
    key,
    base64UrlDecode(signature),
    new TextEncoder().encode(`${header}.${body}`)
  );
  if (!valid) return null;
  const payload = JSON.parse(new TextDecoder().decode(base64UrlDecode(body)));
  if (typeof payload.exp !== "number" || payload.exp * 1000 < Date.now()) return null;
  return payload;
}

async function readJson(request) {
  try {
    return await request.json();
  } catch (e) {
    return null;
  }
}

function isUuid(value) {
  return typeof value === "string" && /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i.test(value);
}

async function handleRegister(env, request) {
  const body = await readJson(request);
  if (!body || !isUuid(body.user_id) || typeof body.salt !== "string" || typeof body.verifier !== "string") {
    return jsonResponse({ error: "user_id (uuid), salt und verifier erforderlich" }, 400);
  }
  const existing = await env.DB.prepare("SELECT user_id FROM users WHERE user_id = ?").bind(body.user_id).first();
  if (existing) return jsonResponse({ error: "user_id bereits registriert" }, 409);
  await env.DB.prepare("INSERT INTO users (user_id, salt, verifier, created_at) VALUES (?, ?, ?, ?)")
    .bind(body.user_id, body.salt, body.verifier, new Date().toISOString())
    .run();
  return jsonResponse({ user_id: body.user_id }, 201);
}

async function handleLogin(env, request) {
  const body = await readJson(request);
  if (!body || !isUuid(body.user_id) || typeof body.verifier !== "string") {
    return jsonResponse({ error: "user_id (uuid) und verifier erforderlich" }, 400);
  }
  const user = await env.DB.prepare("SELECT user_id, salt, verifier FROM users WHERE user_id = ?").bind(body.user_id).first();
  if (!user || user.verifier !== body.verifier) {
    return jsonResponse({ error: "ungültige Zugangsdaten" }, 401);
  }
  const now = Math.floor(Date.now() / 1000);
  const token = await signJWT({ sub: user.user_id, iat: now, exp: now + JWT_TTL_SECONDS }, env.JWT_SECRET);
  return jsonResponse({ token, expires_at: now + JWT_TTL_SECONDS });
}

async function authenticate(env, request) {
  const header = request.headers.get("Authorization") || "";
  const token = header.startsWith("Bearer ") ? header.slice(7) : null;
  if (!token) return null;
  const payload = await verifyJWT(token, env.JWT_SECRET);
  return payload && isUuid(payload.sub) ? payload.sub : null;
}

async function handleSyncPush(env, request, userId) {
  const body = await readJson(request);
  if (!body || typeof body.device_id !== "string" || !Array.isArray(body.blobs)) {
    return jsonResponse({ error: "device_id und blobs[] erforderlich" }, 400);
  }
  const now = new Date().toISOString();
  const statements = body.blobs
    .filter((b) => b && typeof b.key === "string" && typeof b.data === "string")
    .map((b) =>
      env.DB.prepare(
        "INSERT OR REPLACE INTO sync_blobs (user_id, device_id, key, data, updated_at) VALUES (?, ?, ?, ?, ?)"
      ).bind(userId, body.device_id, b.key, b.data, typeof b.updated_at === "string" ? b.updated_at : now)
    );
  if (statements.length > 0) await env.DB.batch(statements);
  return jsonResponse({ stored: statements.length });
}

async function handleSyncPull(env, request, userId) {
  const url = new URL(request.url);
  const since = url.searchParams.get("since");
  const deviceId = url.searchParams.get("device_id");
  let query = "SELECT device_id, key, data, updated_at FROM sync_blobs WHERE user_id = ?";
  const bindings = [userId];
  if (since) {
    query += " AND updated_at > ?";
    bindings.push(since);
  }
  if (deviceId) {
    query += " AND device_id != ?";
    bindings.push(deviceId);
  }
  const result = await env.DB.prepare(query).bind(...bindings).all();
  return jsonResponse({ blobs: result.results || [] });
}

async function handleDeleteAccount(env, userId) {
  await env.DB.batch([
    env.DB.prepare("DELETE FROM sync_blobs WHERE user_id = ?").bind(userId),
    env.DB.prepare("DELETE FROM users WHERE user_id = ?").bind(userId),
  ]);
  return jsonResponse({ deleted: true });
}

export default {
  async fetch(request, env) {
    if (!env.JWT_SECRET) return jsonResponse({ error: "Server nicht konfiguriert (JWT_SECRET fehlt)" }, 500);
    const url = new URL(request.url);
    const path = url.pathname;

    if (path === "/api/register" && request.method === "POST") return handleRegister(env, request);
    if (path === "/api/login" && request.method === "POST") return handleLogin(env, request);

    if (path === "/api/sync/push" && request.method === "POST") {
      const userId = await authenticate(env, request);
      if (!userId) return jsonResponse({ error: "unauthorized" }, 401);
      return handleSyncPush(env, request, userId);
    }
    if (path === "/api/sync/pull" && request.method === "GET") {
      const userId = await authenticate(env, request);
      if (!userId) return jsonResponse({ error: "unauthorized" }, 401);
      return handleSyncPull(env, request, userId);
    }
    if (path === "/api/account" && request.method === "DELETE") {
      const userId = await authenticate(env, request);
      if (!userId) return jsonResponse({ error: "unauthorized" }, 401);
      return handleDeleteAccount(env, userId);
    }
    if (path === "/api/health" && request.method === "GET") return jsonResponse({ ok: true });

    return jsonResponse({ error: "not found" }, 404);
  },
};
