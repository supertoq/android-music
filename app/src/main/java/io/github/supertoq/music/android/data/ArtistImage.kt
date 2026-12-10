package io.github.supertoq.music.android.data

import androidx.room3.Embedded
import androidx.room3.Entity
import androidx.room3.PrimaryKey

/**
 * What was found for an artist's own picture (ArtistImages): the image in the folder above their albums, or none
 * ([image] null), and when that folder was last looked at. [id] is the artist and the folder it was looked for in;
 * [folderUri] the library folder, so the rows go with it when it leaves the library.
 */
@Entity(tableName = "artist_image")
data class ArtistImage(
    @PrimaryKey val id: String,
    val folderUri: String,
    val checkedAt: Long,
    @Embedded(prefix = FolderCover.PREFIX) val image: FolderCover? = null,
)
