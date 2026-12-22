package com.audio.nplayer.core.designsystem.icon

import androidx.annotation.DrawableRes
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import com.audio.nplayer.core.designsystem.R

/** Icon handle backed by a bundled Material Symbols Rounded vector (Apache-2.0). */
@JvmInline
@Immutable
value class ChapterIcon(@param:DrawableRes val resId: Int)

/** The full icon set used by the app. Add new symbols as vector drawables, then list them here. */
object ChapterIcons {
    val Add = ChapterIcon(R.drawable.ic_add)
    val ArrowBack = ChapterIcon(R.drawable.ic_arrow_back)
    val AudioFile = ChapterIcon(R.drawable.ic_audio_file)
    val AutoStories = ChapterIcon(R.drawable.ic_auto_stories)
    val Battery = ChapterIcon(R.drawable.ic_battery_saver)
    val Bedtime = ChapterIcon(R.drawable.ic_bedtime)
    val Bookmark = ChapterIcon(R.drawable.ic_bookmark)
    val BookmarkFilled = ChapterIcon(R.drawable.ic_bookmark_filled)
    val Bookmarks = ChapterIcon(R.drawable.ic_bookmarks)
    val Cast = ChapterIcon(R.drawable.ic_cast)
    val Category = ChapterIcon(R.drawable.ic_category)
    val Check = ChapterIcon(R.drawable.ic_check)
    val ChevronRight = ChapterIcon(R.drawable.ic_chevron_right)
    val Close = ChapterIcon(R.drawable.ic_close)
    val Collections = ChapterIcon(R.drawable.ic_collections_bookmark)
    val DarkMode = ChapterIcon(R.drawable.ic_dark_mode)
    val Delete = ChapterIcon(R.drawable.ic_delete)
    val Devices = ChapterIcon(R.drawable.ic_devices_other)
    val Edit = ChapterIcon(R.drawable.ic_edit)
    val ExpandLess = ChapterIcon(R.drawable.ic_expand_less)
    val ExpandMore = ChapterIcon(R.drawable.ic_expand_more)
    val Favorite = ChapterIcon(R.drawable.ic_favorite)
    val FavoriteFilled = ChapterIcon(R.drawable.ic_favorite_filled)
    val Folder = ChapterIcon(R.drawable.ic_folder)
    val FolderOpen = ChapterIcon(R.drawable.ic_folder_open)
    val Forward30 = ChapterIcon(R.drawable.ic_forward_30)
    val Forward10 = ChapterIcon(R.drawable.ic_forward_10)
    val Forward = ChapterIcon(R.drawable.ic_forward_media)
    val GraphicEq = ChapterIcon(R.drawable.ic_graphic_eq)
    val GridView = ChapterIcon(R.drawable.ic_grid_view)
    val Headphones = ChapterIcon(R.drawable.ic_headphones)
    val Hide = ChapterIcon(R.drawable.ic_hide_source)
    val Dns = ChapterIcon(R.drawable.ic_dns)
    val Home = ChapterIcon(R.drawable.ic_home)
    val HomeFilled = ChapterIcon(R.drawable.ic_home_filled)
    val LocalFire = ChapterIcon(R.drawable.ic_local_fire_department)
    val LibraryAdd = ChapterIcon(R.drawable.ic_library_add)
    val LibraryBooksFilled = ChapterIcon(R.drawable.ic_library_books_filled)
    val PersonFilled = ChapterIcon(R.drawable.ic_person_filled)
    val Refresh = ChapterIcon(R.drawable.ic_refresh)
    val History = ChapterIcon(R.drawable.ic_history)
    val Info = ChapterIcon(R.drawable.ic_info)
    val LibraryBooks = ChapterIcon(R.drawable.ic_library_books)
    val MenuBook = ChapterIcon(R.drawable.ic_menu_book)
    val Mic = ChapterIcon(R.drawable.ic_mic)
    val MoreVert = ChapterIcon(R.drawable.ic_more_vert)
    val Palette = ChapterIcon(R.drawable.ic_palette)
    val Pause = ChapterIcon(R.drawable.ic_pause_filled)
    val PauseCircle = ChapterIcon(R.drawable.ic_pause_circle_filled)
    val Person = ChapterIcon(R.drawable.ic_person)
    val Play = ChapterIcon(R.drawable.ic_play_arrow_filled)
    val PlayCircle = ChapterIcon(R.drawable.ic_play_circle_filled)
    val PlaylistPlay = ChapterIcon(R.drawable.ic_playlist_play)
    val QueueMusic = ChapterIcon(R.drawable.ic_queue_music)
    val Repeat = ChapterIcon(R.drawable.ic_repeat)
    val Replay30 = ChapterIcon(R.drawable.ic_replay_30)
    val Replay10 = ChapterIcon(R.drawable.ic_replay_10)
    val Replay = ChapterIcon(R.drawable.ic_replay)
    val Schedule = ChapterIcon(R.drawable.ic_schedule)
    val Search = ChapterIcon(R.drawable.ic_search)
    val Settings = ChapterIcon(R.drawable.ic_settings)
    val Share = ChapterIcon(R.drawable.ic_share)
    val Shuffle = ChapterIcon(R.drawable.ic_shuffle)
    val SkipNext = ChapterIcon(R.drawable.ic_skip_next)
    val SkipPrevious = ChapterIcon(R.drawable.ic_skip_previous)
    val Sort = ChapterIcon(R.drawable.ic_sort)
    val Speed = ChapterIcon(R.drawable.ic_speed)
    val Stacks = ChapterIcon(R.drawable.ic_stacks)
    val Star = ChapterIcon(R.drawable.ic_star)
    val StarFilled = ChapterIcon(R.drawable.ic_star_filled)
    val Stats = ChapterIcon(R.drawable.ic_bar_chart)
    val Storage = ChapterIcon(R.drawable.ic_storage)
    val Timer = ChapterIcon(R.drawable.ic_timer)
    val Tune = ChapterIcon(R.drawable.ic_tune)
    val ViewList = ChapterIcon(R.drawable.ic_view_list)
    val VolumeUp = ChapterIcon(R.drawable.ic_volume_up)
}

/** Draws a [ChapterIcon]. Pass `contentDescription = null` only for decorative icons. */
@Composable
fun ChapterIconImage(
    icon: ChapterIcon,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    Icon(
        painter = painterResource(icon.resId),
        contentDescription = contentDescription,
        modifier = modifier,
        tint = tint,
    )
}
