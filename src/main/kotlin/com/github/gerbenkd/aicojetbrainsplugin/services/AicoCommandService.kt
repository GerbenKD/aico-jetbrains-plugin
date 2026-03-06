package com.github.gerbenkd.aicojetbrainsplugin.services

import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.util.ExecUtil
import com.intellij.ide.passwordSafe.PasswordSafe
import com.intellij.openapi.components.Service
import com.intellij.openapi.diagnostic.thisLogger
import com.intellij.openapi.project.Project
import com.github.gerbenkd.aicojetbrainsplugin.settings.AicoSettingsConfigurable

@Service(Service.Level.PROJECT)
class AicoCommandService(private val project: Project) {

    private fun execute(vararg args: String): String {
        val basePath = project.basePath ?: return ""
        val commandLine = GeneralCommandLine("aico")
            .withWorkDirectory(basePath)
            .withParameters(*args)

        PasswordSafe.instance.getPassword(AicoSettingsConfigurable.getOpenRouterAttributes())?.takeIf { it.isNotBlank() }?.let {
            commandLine.withEnvironment("OPENROUTER_API_KEY", it)
        }
        PasswordSafe.instance.getPassword(AicoSettingsConfigurable.getOpenAiAttributes())?.takeIf { it.isNotBlank() }?.let {
            commandLine.withEnvironment("OPENAI_API_KEY", it)
        }

        return try {
            val output = ExecUtil.execAndGetOutput(commandLine)
            if (output.exitCode != 0) {
                thisLogger().warn("aico ${args.joinToString(" ")} failed with exit code ${output.exitCode}: ${output.stderr}")
                "Error (exit code ${output.exitCode}):\n${output.stderr}"
            } else {
                output.stdout
            }
        } catch (e: Exception) {
            thisLogger().error("Failed to execute aico command", e)
            "Exception: ${e.message}"
        }
    }

    fun init() {
        execute("init")
    }

    fun add(paths: List<String>) {
        if (paths.isEmpty()) return
        execute("add", *paths.toTypedArray())
    }

    fun drop(paths: List<String>) {
        if (paths.isEmpty()) return
        execute("drop", *paths.toTypedArray())
    }

    fun status(): String {
        return execute("status")
    }

    fun statusJson(): String {
        return execute("status", "--json")
    }

    fun last(): String {
        return execute("last")
    }
}
