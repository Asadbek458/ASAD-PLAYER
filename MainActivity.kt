package com.asad.player

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ContentUris
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.Gravity
import android.view.View
import android.widget.*
import android.graphics.Color
import android.graphics.Typeface

data class Song(val id: Long, val title: String, val artist: String, val uri: Uri)

class MainActivity : Activity() {
    private val gold = Color.rgb(218, 173, 65)
    private val bg = Color.rgb(8, 8, 8)
    private val panel = Color.rgb(24, 24, 24)
    private var songs = mutableListOf<Song>()
    private var player: MediaPlayer? = null
    private var currentSong: Song? = null
    private lateinit var songContainer: LinearLayout
    private lateinit var nowPlaying: TextView
    private lateinit var status: TextView
    private lateinit var favorites: MutableSet<String>
    private lateinit var playlists: MutableSet<String>

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        favorites = getSharedPreferences("asad_player", MODE_PRIVATE)
            .getStringSet("favorites", emptySet())?.toMutableSet() ?: mutableSetOf()
        playlists = getSharedPreferences("asad_player", MODE_PRIVATE)
            .getStringSet("playlists", emptySet())?.toMutableSet() ?: mutableSetOf()
        buildScreen()
        requestAudioPermission()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
            setPadding(dp(18), dp(18), dp(18), dp(12))
        }
        val header = TextView(this).apply {
            text = "♫  ASAD PLAYER"
            textSize = 27f
            setTextColor(gold)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(4))
        }
        root.addView(header)
        val subtitle = TextView(this).apply {
            text = "Musiqangiz — sizning kayfiyatingiz"
            textSize = 13f
            setTextColor(Color.LTGRAY)
            setPadding(0, 0, 0, dp(16))
        }
        root.addView(subtitle)

        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actions.addView(makeButton("Barchasi") { showSongs(songs) })
        actions.addView(makeButton("Sevimlilar") {
            showSongs(songs.filter { favorites.contains(it.id.toString()) })
        })
        actions.addView(makeButton("Pleylistlar") { showPlaylists() })
        root.addView(actions)

        status = TextView(this).apply {
            text = "Telefoningizdagi musiqalar"
            textSize = 18f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(18), 0, dp(10))
        }
        root.addView(status)

        val scroll = ScrollView(this)
        songContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(songContainer)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val playerPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setBackgroundColor(panel)
        }
        nowPlaying = TextView(this).apply {
            text = "Hozir ijro etilmoqda: —"
            textSize = 14f
            setTextColor(gold)
        }
        playerPanel.addView(nowPlaying)
        val controls = LinearLayout(this).apply { gravity = Gravity.CENTER }
        controls.addView(makeButton("⏮") { playPrevious() })
        controls.addView(makeButton("▶ / ⏸") { togglePlayback() })
        controls.addView(makeButton("⏭") { playNext() })
        playerPanel.addView(controls)
        root.addView(playerPanel)
        setContentView(root)
    }

    private fun makeButton(label: String, action: () -> Unit): Button {
        return Button(this).apply {
            text = label
            textSize = 11f
            setTextColor(gold)
            setBackgroundColor(panel)
            setOnClickListener { action() }
        }
    }

    private fun requestAudioPermission() {
        val permission = if (Build.VERSION.SDK_INT >= 33)
            Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
        if (checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) {
            loadSongs()
        } else {
            requestPermissions(arrayOf(permission), 100)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<out String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 100 && grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED) loadSongs()
        else status.text = "Musiqalarni ko‘rish uchun ruxsat kerak."
    }

    private fun loadSongs() {
        songs.clear()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        contentResolver.query(collection, projection, selection, null,
            "${MediaStore.Audio.Media.TITLE} ASC")?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val uri = ContentUris.withAppendedId(collection, id)
                songs.add(Song(id, cursor.getString(titleCol) ?: "Noma’lum qo‘shiq",
                    cursor.getString(artistCol) ?: "Noma’lum ijrochi", uri))
            }
        }
        showSongs(songs)
    }

    private fun showSongs(list: List<Song>) {
        status.text = "Qo‘shiqlar: ${list.size} ta"
        songContainer.removeAllViews()
        if (list.isEmpty()) {
            songContainer.addView(TextView(this).apply {
                text = "Hozircha musiqa topilmadi. Telefoningizga audio fayllar qo‘shing."
                setTextColor(Color.LTGRAY)
                textSize = 15f
                setPadding(0, dp(18), 0, dp(18))
            })
        }
        list.forEach { song ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(10), dp(9), dp(4), dp(9))
                setBackgroundColor(panel)
            }
            val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            info.addView(TextView(this).apply {
                text = song.title
                textSize = 15f
                setTextColor(Color.WHITE)
                typeface = Typeface.DEFAULT_BOLD
            })
            info.addView(TextView(this).apply {
                text = song.artist
                textSize = 12f
                setTextColor(Color.LTGRAY)
            })
            row.addView(info, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(makeButton(if (favorites.contains(song.id.toString())) "★" else "☆") {
                if (!favorites.add(song.id.toString())) favorites.remove(song.id.toString())
                saveData()
                showSongs(list)
            })
            row.addView(makeButton("▶") { play(song) })
            row.setOnLongClickListener {
                addSongToPlaylist(song)
                true
            }
            val params = LinearLayout.LayoutParams(-1, -2)
            params.bottomMargin = dp(7)
            songContainer.addView(row, params)
        }
    }

    private fun play(song: Song) {
        try {
            player?.release()
            player = MediaPlayer().apply {
                setDataSource(this@MainActivity, song.uri)
                setOnCompletionListener { playNext() }
                prepare()
                start()
            }
            currentSong = song
            nowPlaying.text = "Ijro etilmoqda: ${song.title}"
        } catch (e: Exception) {
            Toast.makeText(this, "Bu qo‘shiqni ijro etib bo‘lmadi.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun togglePlayback() {
        val p = player
        if (p == null) {
            songs.firstOrNull()?.let { play(it) }
        } else if (p.isPlaying) p.pause() else p.start()
    }

    private fun playNext() {
        val index = songs.indexOfFirst { it.id == currentSong?.id }
        if (songs.isNotEmpty()) play(songs[(index + 1).coerceAtLeast(0) % songs.size])
    }

    private fun playPrevious() {
        val index = songs.indexOfFirst { it.id == currentSong?.id }
        if (songs.isNotEmpty()) play(songs[(index - 1 + songs.size) % songs.size])
    }

    private fun showPlaylists() {
        status.text = "Mening pleylistlarim"
        songContainer.removeAllViews()
        songContainer.addView(makeButton("+ Yangi pleylist yaratish") { createPlaylist() })
        if (playlists.isEmpty()) {
            songContainer.addView(TextView(this).apply {
                text = "Hali pleylist yo‘q. Yangi pleylist yarating."
                setTextColor(Color.LTGRAY)
                setPadding(0, dp(16), 0, 0)
            })
        }
        playlists.sorted().forEach { name ->
            songContainer.addView(makeButton("♫  $name") {
                val ids = getSharedPreferences("asad_player", MODE_PRIVATE)
                    .getStringSet("playlist_$name", emptySet()) ?: emptySet()
                showSongs(songs.filter { ids.contains(it.id.toString()) })
            })
        }
    }

    private fun createPlaylist() {
        val input = EditText(this).apply { hint = "Pleylist nomi" }
        AlertDialog.Builder(this)
            .setTitle("Yangi pleylist")
            .setView(input)
            .setNegativeButton("Bekor qilish", null)
            .setPositiveButton("Yaratish") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotEmpty()) {
                    playlists.add(name)
                    saveData()
                    showPlaylists()
                }
            }.show()
    }

    private fun addSongToPlaylist(song: Song) {
        if (playlists.isEmpty()) {
            Toast.makeText(this, "Avval pleylist yarating.", Toast.LENGTH_SHORT).show()
            return
        }
        val names = playlists.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Qaysi pleylistga qo‘shilsin?")
            .setItems(names) { _, which ->
                val key = "playlist_${names[which]}"
                val set = getSharedPreferences("asad_player", MODE_PRIVATE)
                    .getStringSet(key, emptySet())?.toMutableSet() ?: mutableSetOf()
                set.add(song.id.toString())
                getSharedPreferences("asad_player", MODE_PRIVATE).edit()
                    .putStringSet(key, set).apply()
                Toast.makeText(this, "Pleylistga qo‘shildi.", Toast.LENGTH_SHORT).show()
            }.show()
    }

    private fun saveData() {
        getSharedPreferences("asad_player", MODE_PRIVATE).edit()
            .putStringSet("favorites", favorites)
            .putStringSet("playlists", playlists).apply()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        player?.release()
        player = null
        super.onDestroy()
    }
}
