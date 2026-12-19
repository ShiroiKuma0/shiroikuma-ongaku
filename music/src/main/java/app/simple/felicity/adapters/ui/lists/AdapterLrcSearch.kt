package app.simple.felicity.adapters.ui.lists

import app.simple.felicity.preferences.ShiroikumaPreferences
import android.text.format.DateUtils
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.AsyncDifferConfig
import androidx.recyclerview.widget.AsyncListDiffer
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListUpdateCallback
import androidx.recyclerview.widget.RecyclerView
import app.simple.felicity.R
import app.simple.felicity.databinding.AdapterLrcSearchBinding
import app.simple.felicity.decorations.overscroll.VerticalListViewHolder
import app.simple.felicity.decorations.utils.TextViewUtils.setEndDrawable
import app.simple.felicity.repository.models.LrcLibResponse
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * RecyclerView adapter for displaying a list of [LrcLibResponse] search results in
 * the [app.simple.felicity.ui.subpanels.LyricsSearch] panel.
 *
 * Each item shows the track name, artist name, and album with duration. Tapping an item
 * invokes [onItemClick] so the panel can download and save the selected LRC entry.
 *
 * @param targetDuration the duration of the current audio in milliseconds.
 * @param onItemClick callback invoked with the tapped [LrcLibResponse].
 *
 * @author Hamza417
 */
class AdapterLrcSearch(
        private val targetDuration: Long,
        private val onItemClick: (LrcLibResponse) -> Unit
) : RecyclerView.Adapter<AdapterLrcSearch.LrcViewHolder>() {

    private val diffCallback = object : DiffUtil.ItemCallback<LrcLibResponse>() {
        override fun areItemsTheSame(oldItem: LrcLibResponse, newItem: LrcLibResponse): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: LrcLibResponse, newItem: LrcLibResponse): Boolean {
            return oldItem == newItem
        }
    }

    private val listUpdateCallback = object : ListUpdateCallback {
        override fun onInserted(position: Int, count: Int) {
            notifyItemRangeInserted(position, count)
        }

        override fun onRemoved(position: Int, count: Int) {
            notifyItemRangeRemoved(position, count)
        }

        override fun onMoved(fromPosition: Int, toPosition: Int) {
            notifyItemMoved(fromPosition, toPosition)
        }

        override fun onChanged(position: Int, count: Int, payload: Any?) {
            notifyItemRangeChanged(position, count, payload)
        }
    }

    private val differ = AsyncListDiffer(
            listUpdateCallback,
            AsyncDifferConfig.Builder(diffCallback).build()
    )

    private val results: List<LrcLibResponse>
        get() = differ.currentList

    init {
        setHasStableIds(true)
    }

    override fun getItemId(position: Int): Long = results[position].id.toLong()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): LrcViewHolder {
        val binding = AdapterLrcSearchBinding.inflate(
                LayoutInflater.from(parent.context), parent, false
        )
        return LrcViewHolder(binding)
    }

    override fun onBindViewHolder(holder: LrcViewHolder, position: Int) {
        holder.bind(results[position])
    }

    override fun getItemCount(): Int = results.size

    /**
     * Submits a new list of [LrcLibResponse] items using [AsyncListDiffer] for efficient
     * diff-based updates.
     *
     * @param newResults the updated list of search results to display.
     */
    fun updateResults(newResults: List<LrcLibResponse>) {
        differ.submitList(newResults.toList())
    }

    inner class LrcViewHolder(private val binding: AdapterLrcSearchBinding) :
            VerticalListViewHolder(binding.root) {

        /**
         * Binds a [LrcLibResponse] to the item views and wires up the click listener.
         *
         * @param response the LRC search result to display.
         */
        fun bind(response: LrcLibResponse) {
            binding.trackName.text = response.trackName
            binding.artistName.text = response.artistName

            val album = response.albumName?.takeIf { it.isNotBlank() }
            val duration = DateUtils.formatElapsedTime(response.duration.toLong())

            // Fork: the source, and how far this version's length is from the song's.
            val apart = (response.duration - targetDuration / 1000.0).roundToInt()
            val length = if (targetDuration > 0L && apart != 0) "$duration (${if (apart > 0) "+" else "−"}${abs(apart)} s)" else duration
            // Fork: a version without times is the lesser one — it cannot follow the song. It
            // says so first on its line, in the warning orange, and its row is dimmed.
            val untimed = response.syncedLyrics.isNullOrBlank()
            val line = listOfNotNull(album, length, response.sourceName).joinToString(" · ")
            binding.albumDuration.text = if (untimed) {
                val note = binding.root.context.getString(R.string.sk_lyrics_untimed_note)
                android.text.SpannableString("$note · $line").apply {
                    setSpan(android.text.style.ForegroundColorSpan(
                            ShiroikumaPreferences.getEffectiveColor(ShiroikumaPreferences.MENU_ICON_SHARE)),
                            0, note.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    setSpan(android.text.style.StyleSpan(android.graphics.Typeface.BOLD),
                            0, note.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            } else line
            val strength = if (untimed) 0.55F else 1F
            binding.trackName.alpha = strength
            binding.artistName.alpha = strength
            binding.lyricsPreview.alpha = strength

            val isBestMatch = !untimed && abs(response.duration - (targetDuration / 1000.0)) <= 5.0

            if (isBestMatch) {
                binding.trackName.setEndDrawable(R.drawable.ic_star_16dp)
            } else {
                binding.trackName.setEndDrawable(0)
            }

            binding.syncedBadge.visibility =
                if (response.hasLineSync && !response.hasWordSync) View.VISIBLE else View.GONE

            binding.wordSyncBadge.visibility =
                if (response.hasWordSync) View.VISIBLE else View.GONE

            binding.instrumentalBadge.visibility =
                if (response.isInstrumental) View.VISIBLE else View.GONE

            val previewText = response.syncedLyrics?.trim() ?: response.plainLyrics?.trim()
            if (!previewText.isNullOrBlank()) {
                binding.lyricsPreview.text = previewText
                binding.lyricsPreview.visibility = View.VISIBLE
            } else {
                binding.lyricsPreview.visibility = View.GONE
            }

            binding.container.setOnClickListener {
                onItemClick(response)
            }
        }
    }
}

