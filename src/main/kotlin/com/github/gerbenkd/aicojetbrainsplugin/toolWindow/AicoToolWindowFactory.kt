package com.github.gerbenkd.aicojetbrainsplugin.toolWindow

import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.intellij.openapi.project.guessProjectDir
import com.intellij.openapi.wm.ToolWindow
import com.intellij.openapi.wm.ToolWindowFactory
import com.google.gson.JsonParser
import com.intellij.notification.NotificationGroupManager
import com.intellij.notification.NotificationType
import com.intellij.openapi.util.io.FileUtil
import com.intellij.openapi.vcs.changes.patch.ApplyPatchAction
import com.intellij.openapi.vfs.LocalFileSystem
import com.intellij.ui.components.JBLabel
import com.intellij.ui.components.JBScrollPane
import com.intellij.ui.content.ContentFactory
import com.intellij.icons.AllIcons
import com.intellij.openapi.fileTypes.FileTypeManager
import com.intellij.ui.ColoredTreeCellRenderer
import com.intellij.ui.treeStructure.Tree
import com.intellij.util.ui.tree.TreeUtil
import com.github.gerbenkd.aicojetbrainsplugin.services.AicoCommandService
import java.awt.BorderLayout
import java.awt.FlowLayout
import javax.swing.JButton
import javax.swing.JPanel
import javax.swing.tree.DefaultMutableTreeNode
import javax.swing.tree.DefaultTreeModel

class AicoToolWindowFactory : ToolWindowFactory {

    override fun createToolWindowContent(project: Project, toolWindow: ToolWindow) {
        val aicoToolWindow = AicoToolWindow(toolWindow)
        val content = ContentFactory.getInstance().createContent(aicoToolWindow.getContent(), null, false)
        toolWindow.contentManager.addContent(content)
    }

    override fun shouldBeAvailable(project: Project) = true

    class AicoToolWindow(private val toolWindow: ToolWindow) {

        init {
            toolWindow.project.messageBus.connect(toolWindow.disposable).subscribe(
                com.github.gerbenkd.aicojetbrainsplugin.listeners.AicoContextListener.TOPIC,
                object : com.github.gerbenkd.aicojetbrainsplugin.listeners.AicoContextListener {
                    override fun onContextChanged() {
                        refreshContext()
                    }
                }
            )
        }

        private val service = toolWindow.project.service<AicoCommandService>()
        private val sessionLabel = JBLabel("Session: Loading...")
        private val modelLabel = JBLabel("Model: -")
        private val tokensLabel = JBLabel("Tokens: -")
        private val statusPanel = JPanel(BorderLayout()).apply {
            border = javax.swing.BorderFactory.createEmptyBorder(5, 5, 5, 5)
            add(sessionLabel, BorderLayout.NORTH)
            val detailsPanel = JPanel(BorderLayout())
            detailsPanel.add(modelLabel, BorderLayout.WEST)
            detailsPanel.add(tokensLabel, BorderLayout.EAST)
            add(detailsPanel, BorderLayout.SOUTH)
        }
        
        private val rootNode = DefaultMutableTreeNode("Context")
        private val treeModel = DefaultTreeModel(rootNode)
        private val fileTree = Tree(treeModel).apply {
            isRootVisible = false
            showsRootHandles = true
            cellRenderer = object : ColoredTreeCellRenderer() {
                override fun customizeCellRenderer(
                    tree: javax.swing.JTree,
                    value: Any?,
                    selected: Boolean,
                    expanded: Boolean,
                    leaf: Boolean,
                    row: Int,
                    hasFocus: Boolean
                ) {
                    val node = value as? DefaultMutableTreeNode ?: return
                    val text = node.userObject?.toString() ?: ""
                    append(text)

                    if (text == "Loading..." || text == "No files in context." || text.startsWith("Failed to parse") || text.startsWith("Error parsing")) {
                        icon = null
                    } else if (leaf) {
                        icon = FileTypeManager.getInstance().getFileTypeByFileName(text).icon
                    } else {
                        icon = AllIcons.Nodes.Folder
                    }
                }
            }
        }

        fun getContent(): javax.swing.JComponent {
            val rightPanel = JPanel(BorderLayout())
            
            rightPanel.add(statusPanel, BorderLayout.NORTH)

            // List area (Center)
            rightPanel.add(JBScrollPane(fileTree), BorderLayout.CENTER)

            val terminalRunner = org.jetbrains.plugins.terminal.LocalTerminalDirectRunner(toolWindow.project)
            @Suppress("removal") val terminalWidget = terminalRunner.createTerminalWidget(toolWindow.project, toolWindow.project.guessProjectDir())

            val properties = com.intellij.ide.util.PropertiesComponent.getInstance()
            val isVertical = properties.getBoolean("Aico.UseVerticalLayout", false)

            val splitter = com.intellij.ui.JBSplitter(isVertical, 0.6f)
            if (isVertical) {
                splitter.firstComponent = rightPanel
                splitter.secondComponent = terminalWidget as javax.swing.JComponent
            } else {
                splitter.firstComponent = terminalWidget as javax.swing.JComponent
                splitter.secondComponent = rightPanel
            }

            // Button area (Bottom)
            val buttonPanel = JPanel(BorderLayout())
            
            val btnRefresh = JButton("Refresh Context").apply {
                addActionListener { refreshContext() }
            }
            val btnDrop = JButton("Drop Selected").apply {
                addActionListener { dropSelected() }
            }
            val btnReview = JButton("Review Last Patch").apply {
                addActionListener { reviewDiff() }
            }
            val btnToggle = JButton("Toggle Layout").apply {
                addActionListener {
                    val currentVertical = properties.getBoolean("Aico.UseVerticalLayout", false)
                    val newVertical = !currentVertical
                    properties.setValue("Aico.UseVerticalLayout", newVertical)
                    
                    splitter.firstComponent = null
                    splitter.secondComponent = null
                    
                    splitter.orientation = newVertical
                    if (newVertical) {
                        splitter.firstComponent = rightPanel
                        splitter.secondComponent = terminalWidget as javax.swing.JComponent
                    } else {
                        splitter.firstComponent = terminalWidget as javax.swing.JComponent
                        splitter.secondComponent = rightPanel
                    }
                    splitter.revalidate()
                    splitter.repaint()
                }
            }

            val rightButtonPanel = JPanel(FlowLayout(FlowLayout.RIGHT))
            rightButtonPanel.add(btnToggle)
            rightButtonPanel.add(btnRefresh)
            rightButtonPanel.add(btnDrop)

            buttonPanel.add(btnReview, BorderLayout.WEST)
            buttonPanel.add(rightButtonPanel, BorderLayout.EAST)

            rightPanel.add(buttonPanel, BorderLayout.SOUTH)
            
            // Initial load
            refreshContext()

            return splitter
        }

        private fun refreshContext() {
            rootNode.removeAllChildren()
            rootNode.add(DefaultMutableTreeNode("Loading..."))
            treeModel.reload()
            fileTree.isEnabled = false

            ApplicationManager.getApplication().executeOnPooledThread {
                val jsonStr = service.statusJson()
                val newItems = mutableListOf<String>()
                var parsedSessionName = "Session: Unknown"
                var parsedModel = "Model: Unknown"
                var parsedTokens = "Tokens: 0"

                try {
                    val jsonStart = jsonStr.indexOf("{")
                    if (jsonStart != -1) {
                        val cleanJson = jsonStr.substring(jsonStart)
                        val jsonObject = JsonParser.parseString(cleanJson).asJsonObject
                        
                        val sessionName = if (jsonObject.has("session_name")) jsonObject.get("session_name").asString else "Unknown"
                        val model = if (jsonObject.has("model")) jsonObject.get("model").asString else "Unknown"
                        val tokens = if (jsonObject.has("total_tokens")) jsonObject.get("total_tokens").asString else "0"
                        
                        parsedSessionName = "Session: $sessionName"
                        parsedModel = "Model: $model"
                        parsedTokens = "Tokens: $tokens"

                        if (jsonObject.has("context_files")) {
                            val filesArray = jsonObject.getAsJsonArray("context_files")
                            for (element in filesArray) {
                                newItems.add(element.asString)
                            }
                        }
                    } else {
                        newItems.add("Failed to parse JSON:")
                        newItems.addAll(jsonStr.lines())
                    }
                } catch (e: Exception) {
                    newItems.add("Error parsing status:")
                    newItems.add(e.message ?: "Unknown error")
                }

                ApplicationManager.getApplication().invokeLater {
                    sessionLabel.text = parsedSessionName
                    modelLabel.text = parsedModel
                    tokensLabel.text = parsedTokens
                    rootNode.removeAllChildren()
                    
                    if (newItems.isEmpty()) {
                        rootNode.add(DefaultMutableTreeNode("No files in context."))
                    } else {
                        for (path in newItems) {
                            if (path.startsWith("Failed to parse") || path.startsWith("Error parsing")) {
                                rootNode.add(DefaultMutableTreeNode(path))
                                continue
                            }
                            var current = rootNode
                            val parts = path.split("/")
                            for (part in parts) {
                                var found: DefaultMutableTreeNode? = null
                                for (i in 0 until current.childCount) {
                                    val child = current.getChildAt(i) as DefaultMutableTreeNode
                                    if (child.userObject == part) {
                                        found = child
                                        break
                                    }
                                }
                                if (found == null) {
                                    found = DefaultMutableTreeNode(part)
                                    current.add(found)
                                }
                                current = found
                            }
                        }
                    }
                    treeModel.reload()
                    TreeUtil.expandAll(fileTree)
                    fileTree.isEnabled = true
                }
            }
        }

        private fun dropSelected() {
            val paths = fileTree.selectionPaths ?: return
            val filesToDrop = mutableSetOf<String>()
            
            for (path in paths) {
                val node = path.lastPathComponent as DefaultMutableTreeNode
                val e = node.depthFirstEnumeration()
                while (e.hasMoreElements()) {
                    val descendant = e.nextElement() as DefaultMutableTreeNode
                    if (descendant.isLeaf && 
                        descendant.userObject != "Loading..." && 
                        descendant.userObject != "No files in context." && 
                        !descendant.userObject.toString().startsWith("Failed to parse") && 
                        !descendant.userObject.toString().startsWith("Error parsing")
                    ) {
                        val fullPath = descendant.path.toList().drop(1).joinToString("/") { (it as DefaultMutableTreeNode).userObject.toString() }
                        filesToDrop.add(fullPath)
                    }
                }
            }
            
            if (filesToDrop.isEmpty()) return

            fileTree.isEnabled = false
            ApplicationManager.getApplication().executeOnPooledThread {
                service.drop(filesToDrop.toList())
                ApplicationManager.getApplication().invokeLater {
                    refreshContext()
                }
            }
        }

        private fun reviewDiff() {
            ApplicationManager.getApplication().executeOnPooledThread {
                val diff = service.last()
                if (diff.isBlank() || diff.startsWith("Error")) {
                    return@executeOnPooledThread
                }
                
                if (!diff.contains("---") && !diff.contains("+++")) {
                    ApplicationManager.getApplication().invokeLater {
                        NotificationGroupManager.getInstance()
                            .getNotificationGroup("Aico Notifications")
                            .createNotification("The last output is not a valid diff.", NotificationType.WARNING)
                            .notify(toolWindow.project)
                    }
                    return@executeOnPooledThread
                }

                ApplicationManager.getApplication().invokeLater {
                    val tempFile = FileUtil.createTempFile("aico_", ".patch", true)
                    tempFile.writeText(diff)
                    val virtualFile = LocalFileSystem.getInstance().refreshAndFindFileByIoFile(tempFile)
                    if (virtualFile != null) {
                        ApplyPatchAction.showApplyPatch(toolWindow.project, virtualFile)
                    }
                }
            }
        }
    }
}
