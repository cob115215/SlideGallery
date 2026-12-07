package com.example.slidegallery.data.repository

import android.content.ContentUris
import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import com.example.slidegallery.data.model.Photo
import com.example.slidegallery.data.model.PhotoGroup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

class MediaRepository(private val context: Context) {

    /**
     * 读取本地全部图片，并对外暴露为 Flow。
     * 注册 ContentObserver，系统相册发生增删时自动重新发射，无需手动刷新。
     */
    fun observePhotos(): Flow<List<Photo>> = callbackFlow {
        val handler = Handler(Looper.getMainLooper())
        val observer = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                super.onChange(selfChange)
                try {
                    trySend(queryPhotos())
                } catch (_: Exception) {
                    // 媒体库正在变更时查询可能抛异常，忽略本次，等待下一次通知
                }
            }
        }

        val resolver = context.contentResolver
        resolver.registerContentObserver(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            true,
            observer
        )

        // 首次发射
        try {
            trySend(withContext(Dispatchers.IO) { queryPhotos() })
        } catch (_: Exception) {
            trySend(emptyList())
        }

        awaitClose { resolver.unregisterContentObserver(observer) }
    }.flowOn(Dispatchers.IO)

    private fun queryPhotos(): List<Photo> {
        val photos = ArrayList<Photo>()

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

        val projection = arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DISPLAY_NAME,
            MediaStore.Images.Media.DATE_TAKEN,
            MediaStore.Images.Media.DATE_ADDED,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT,
            MediaStore.Images.Media.SIZE
        )

        // 以拍摄时间倒序；DATE_TAKEN 缺失时退回 DATE_ADDED
        val sortOrder = "${MediaStore.Images.Media.DATE_TAKEN} DESC, ${MediaStore.Images.Media.DATE_ADDED} DESC"

        context.contentResolver.query(collection, projection, null, null, sortOrder)
            ?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val dateTakenCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN)
                val dateAddedCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
                val wCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
                val hCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val taken = cursor.getLong(dateTakenCol).takeIf { it > 0L }
                        ?: (cursor.getLong(dateAddedCol) * 1000L)
                    photos.add(
                        Photo(
                            id = id,
                            uri = ContentUris.withAppendedId(
                                MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id
                            ),
                            displayName = cursor.getString(nameCol) ?: "IMG_$id",
                            dateTaken = taken,
                            width = cursor.getInt(wCol),
                            height = cursor.getInt(hCol),
                            size = cursor.getLong(sizeCol)
                        )
                    )
                }
            }
        return photos
    }

    /** 按相对日期分组，保持新→旧顺序 */
    fun groupByDate(photos: List<Photo>): List<PhotoGroup> =
        photos
            .groupBy { it.dateGroup }
            .map { (key, items) ->
                PhotoGroup(
                    key = key,
                    label = Photo.relativeGroupLabel(items.first().dateTaken),
                    photos = items
                )
            }
            .sortedByDescending { it.photos.first().dateTaken }

    /** 校验某个 Uri 目前是否仍可读（幻灯片加载失败时用于给出可操作提示） */
    fun isUriReadable(uri: Uri): Boolean = try {
        context.contentResolver.openInputStream(uri)?.use { true } ?: false
    } catch (e: Exception) {
        false
    }
}
