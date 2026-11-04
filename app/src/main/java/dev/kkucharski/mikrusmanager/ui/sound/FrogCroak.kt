package dev.kkucharski.mikrusmanager.ui.sound

import android.content.Context
import android.media.MediaPlayer
import dev.kkucharski.mikrusmanager.R

/** Odtwarza rechot żaby (`res/raw/frog_croak.ogg`) — żart dla serwerów Frog (nie mają API). */
object FrogCroak {

    fun play(context: Context) {
        runCatching {
            val player = MediaPlayer.create(context.applicationContext, R.raw.frog_croak) ?: return
            player.setOnCompletionListener { it.release() }
            player.setOnErrorListener { mp, _, _ ->
                mp.release()
                true
            }
            player.start()
        }
    }
}
