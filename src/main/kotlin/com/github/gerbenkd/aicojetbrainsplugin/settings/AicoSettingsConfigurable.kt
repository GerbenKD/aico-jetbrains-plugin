package com.github.gerbenkd.aicojetbrainsplugin.settings

import com.intellij.credentialStore.CredentialAttributes
import com.intellij.credentialStore.Credentials
import com.intellij.credentialStore.generateServiceName
import com.intellij.ide.passwordSafe.PasswordSafe
import com.intellij.openapi.options.Configurable
import com.intellij.ui.components.JBPasswordField
import com.intellij.util.ui.FormBuilder
import javax.swing.JComponent
import javax.swing.JPanel

class AicoSettingsConfigurable : Configurable {
    private var myPanel: JPanel? = null
    private var openRouterKeyField: JBPasswordField? = null
    private var openAiKeyField: JBPasswordField? = null

    override fun getDisplayName(): String = "Aico"

    override fun createComponent(): JComponent? {
        openRouterKeyField = JBPasswordField()
        openAiKeyField = JBPasswordField()

        myPanel = FormBuilder.createFormBuilder()
            .addLabeledComponent("OpenRouter API Key:", openRouterKeyField!!)
            .addLabeledComponent("OpenAI API Key:", openAiKeyField!!)
            .addComponentFillVertically(JPanel(), 0)
            .panel

        return myPanel
    }

    override fun isModified(): Boolean {
        val safe = PasswordSafe.instance
        val currentOpenRouter = safe.getPassword(getOpenRouterAttributes()) ?: ""
        val currentOpenAi = safe.getPassword(getOpenAiAttributes()) ?: ""

        val newOpenRouter = String(openRouterKeyField?.password ?: CharArray(0))
        val newOpenAi = String(openAiKeyField?.password ?: CharArray(0))

        return currentOpenRouter != newOpenRouter || currentOpenAi != newOpenAi
    }

    override fun apply() {
        val newOpenRouter = String(openRouterKeyField?.password ?: CharArray(0))
        val newOpenAi = String(openAiKeyField?.password ?: CharArray(0))

        PasswordSafe.instance.set(getOpenRouterAttributes(), Credentials("AicoPlugin", newOpenRouter))
        PasswordSafe.instance.set(getOpenAiAttributes(), Credentials("AicoPlugin", newOpenAi))
    }

    override fun reset() {
        val safe = PasswordSafe.instance
        openRouterKeyField?.text = safe.getPassword(getOpenRouterAttributes()) ?: ""
        openAiKeyField?.text = safe.getPassword(getOpenAiAttributes()) ?: ""
    }

    override fun disposeUIResources() {
        myPanel = null
        openRouterKeyField = null
        openAiKeyField = null
    }

    companion object {
        fun getOpenRouterAttributes(): CredentialAttributes {
            return CredentialAttributes(generateServiceName("AicoPlugin", "OPENROUTER_API_KEY"))
        }

        fun getOpenAiAttributes(): CredentialAttributes {
            return CredentialAttributes(generateServiceName("AicoPlugin", "OPENAI_API_KEY"))
        }
    }
}
