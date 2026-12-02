package pl.nightbosman.klisza.core.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "archive_arrivals", indices = [Index("albumId")],
    foreignKeys = [ForeignKey(entity = MediaItemEntity::class, parentColumns = ["mediaId"],
        childColumns = ["mediaId"], onDelete = ForeignKey.CASCADE)])
data class ArchiveArrival(@PrimaryKey val mediaId: String, val albumId: String, val automatic: Boolean)
