package com.music.bitchord

import androidx.core.content.FileProvider

/**
 * Dedicated FileProvider subclass for BitChord so its authority and paths XML
 * do not collide with Session's FileProvider in the merged manifest.
 */
class BitChordFileProvider : FileProvider(R.xml.file_paths)
