package com.github.gerbenkd.aicojetbrainsplugin.listeners

import com.intellij.util.messages.Topic

interface AicoContextListener {
    fun onContextChanged()

    companion object {
        @JvmField
        val TOPIC: Topic<AicoContextListener> = Topic.create("Aico Context Changed", AicoContextListener::class.java)
    }
}
