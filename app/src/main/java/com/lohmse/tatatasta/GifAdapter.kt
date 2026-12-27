package com.lohmse.tatatasta

import android.content.Context
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.ImageView
import java.io.File
import java.net.URL

data class GifItem(
    val name: String,
    val thumbUrl: String = "",
    val fullUrl: String = "",
    val thumbFile: File? = null,
    val isLocal: Boolean = false
)

class GifAdapter(private val context: Context) : BaseAdapter() {

    private val items = mutableListOf<GifItem>()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun update(newItems: List<GifItem>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    override fun getCount(): Int = items.size

    override fun getItem(position: Int): GifItem = items[position]

    override fun getItemId(position: Int): Long = position.toLong()

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val imageView = (convertView as? ImageView) ?: ImageView(context).apply {
            layoutParams = AbsListView.LayoutParams(240, 240)
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        val item = items[position]
        if (item.isLocal) {
            imageView.tag = null
            imageView.setImageBitmap(BitmapFactory.decodeFile(item.thumbFile?.absolutePath))
        } else {
            imageView.tag = item.thumbUrl
            imageView.setImageBitmap(null)
            Thread {
                try {
                    val bitmap = BitmapFactory.decodeStream(URL(item.thumbUrl).openStream())
                    mainHandler.post {
                        if (imageView.tag == item.thumbUrl) imageView.setImageBitmap(bitmap)
                    }
                } catch (e: Exception) {
                    // Thumbnail nicht laden – Platzhalter bleibt leer
                }
            }.start()
        }
        return imageView
    }
}
