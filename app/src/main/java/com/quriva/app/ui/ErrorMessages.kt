package com.quriva.app.ui

/**
 * Translates known Indonesian error messages coming from the data layer so
 * every user-visible error follows the selected interface language.
 *
 * Messages that are already in the target language, or unknown technical text
 * from platform libraries, pass through unchanged.
 */
fun localizeErrorMessage(message: String?, english: Boolean): String? {
    if (message.isNullOrBlank() || !english) return message
    exactMessages[message]?.let { return it }
    for ((pattern, replace) in patternMessages) {
        val match = pattern.matchEntire(message) ?: continue
        return replace(match)
    }
    return message
}

private val exactMessages = mapOf(
    // QuranApi
    "Audio untuk surah ini tidak tersedia." to "Audio for this surah is not available.",
    "Tafsir untuk ayat ini tidak tersedia." to "Tafsir for this verse is not available.",
    "Tafsir untuk ayat ini kosong." to "Tafsir for this verse is empty.",
    "Audio tidak tersedia." to "Audio is not available.",
    "Respons server tidak dapat dibaca." to "The server response could not be read.",
    // AppUpdate
    "Batas pemeriksaan pembaruan tercapai. Coba lagi beberapa saat lagi." to
        "The update check limit was reached. Try again in a moment.",
    "Gagal memeriksa pembaruan." to "Failed to check for updates.",
    "Tidak ada koneksi internet. Coba lagi saat online." to
        "No internet connection. Try again when online.",
    "Koneksi terlalu lama. Coba lagi." to "The connection timed out. Try again.",
    // UpdateDownloader
    "Alamat pembaruan tidak aman." to "The update address is not secure.",
    "Berkas pembaruan tidak lengkap. Coba unduh lagi." to
        "The update file is incomplete. Download it again.",
    "Ukuran berkas pembaruan tidak sesuai. Coba lagi." to
        "The update file size does not match. Try again.",
    "Berkas pembaruan tidak dapat disimpan dengan aman." to
        "The update file could not be saved safely.",
    // Audio download
    "File audio rusak" to "The audio file is corrupted.",
    "Audio tidak lengkap" to "Audio is incomplete.",
    "Audio tidak dapat disimpan dengan aman." to "Audio could not be saved safely.",
    "Status unduhan tidak dapat disimpan." to "The download status could not be saved.",
    // Qari catalog
    "Format katalog qari tidak dikenali" to "The reciter catalog format is not recognized.",
    "Way2Quran belum mengembalikan data qari." to "Way2Quran did not return any reciter data.",
    "Tidak ada koneksi untuk memperbarui katalog qari." to
        "No connection to update the reciter catalog.",
    "Pembaruan katalog qari melewati batas waktu." to
        "Updating the reciter catalog timed out.",
    "Katalog qari belum dapat diperbarui." to "The reciter catalog could not be updated.",
    // View-model fallbacks
    "Direktori qari belum dapat dimuat." to "The reciter directory could not be loaded.",
    "Halaman berikutnya belum dapat dimuat." to "The next page could not be loaded.",
    "Indeks surah tidak ditemukan." to "The surah index was not found.",
    "Gagal memuat data surah." to "Failed to load surah data.",
    "Daftar juz gagal dimuat." to "Failed to load the juz list.",
    "Indeks pencarian gagal dimuat." to "Failed to load the search index.",
    "Detail qari belum dapat dimuat." to "The reciter details could not be loaded.",
    "Katalog qari belum dapat dimuat." to "The reciter catalog could not be loaded.",
    // Audio player
    "Pemutar audio tidak dapat disiapkan." to "The audio player could not be prepared.",
    "Tidak dapat terhubung ke server audio. Periksa koneksi internet." to
        "Cannot reach the audio server. Check your internet connection.",
    "File audio tidak ditemukan." to "Audio file not found.",
    "Audio gagal diputar. Coba lagi." to "Audio playback failed. Try again."
)

private val patternMessages: List<Pair<Regex, (MatchResult) -> String>> = listOf(
    Regex("""Server mengembalikan kode (\d+)\.$""") to { m ->
        "Server returned code ${m.groupValues[1]}."
    },
    Regex("""Server mengembalikan kode (\d+) saat mengunduh pembaruan\.$""") to { m ->
        "Server returned code ${m.groupValues[1]} while downloading the update."
    },
    Regex("""Server audio mengembalikan kode (\d+)\.$""") to { m ->
        "The audio server returned code ${m.groupValues[1]}."
    },
    Regex("""Provider merespons HTTP (\d+)$""") to { m ->
        "Provider responded HTTP ${m.groupValues[1]}"
    },
    Regex("""Halaman direktori (\d+) gagal dimuat\.$""") to { m ->
        "Directory page ${m.groupValues[1]} failed to load."
    },
    Regex("""Direktori Way2Quran melebihi (\d+) halaman\.$""") to { m ->
        "The Way2Quran directory exceeds ${m.groupValues[1]} pages."
    },
    Regex("""Detail qari (.+) kosong$""") to { m ->
        "Reciter details for ${m.groupValues[1]} are empty."
    },
    Regex("""Audio ayat (\d+:\d+) belum tersedia\.$""") to { m ->
        "Audio for verse ${m.groupValues[1]} is not available yet."
    },
    Regex("""Berkas audio ayat (.+) tidak lengkap\.$""") to { m ->
        "The audio file for verse ${m.groupValues[1]} is incomplete."
    }
)
