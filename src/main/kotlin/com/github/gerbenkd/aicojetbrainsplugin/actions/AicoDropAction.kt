package com.github.gerbenkd.aicojetbrainsplugin.actions

import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.actionSystem.AnAction
import com.intellij.openapi.actionSystem.ActionUpdateThread
import com.intellij.openapi.actionSystem.AnActionEvent
import com.intellij.openapi.actionSystem.CommonDataKeys
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.service
import com.intellij.openapi.project.guessProjectDir
import com.intellij.openapi.vfs.VfsUtilCore
import com.github.gerbenkd.aicojetbrainsplugin.listeners.AicoContextListener
import com.github.gerbenkd.aicojetbrainsplugin.services.AicoCommandService

class AicoDropAction : AnAction() {

    override fun getActionUpdateThread(): ActionUpdateThread = ActionUpdateThread.BGT

    override fun actionPerformed(e: AnActionEvent) {
        val project = e.project ?: return
        val files = e.getData(CommonDataKeys.VIRTUAL_FILE_ARRAY) ?: return
        if (files.isEmpty()) return

        val baseDir = project.guessProjectDir() ?: return
        val paths = files.mapNotNull { VfsUtilCore.getRelativePath(it, baseDir) }
        val service = project.service<AicoCommandService>()
        
        ApplicationManager.getApplication().executeOnPooledThread {
            service.drop(paths)
            project.messageBus.syncPublisher(AicoContextListener.TOPIC).onContextChanged()

            NotificationGroupManager.getInstance()
                .getNotificationGroup("Aico Notifications")
                .createNotification("Aico: Dropped ${files.size} file(s) from context", NotificationType.INFORMATION)
                .notify(project)
        }
    }

    override fun update(e: AnActionEvent) {
        val project = e.project
        val files = e.getData(CommonDataKeys.VIRTUAL_FILE_ARRAY)
        e.presentation.isEnabledAndVisible = project != null && !files.isNullOrEmpty()
    }
}
