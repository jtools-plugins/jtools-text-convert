package com.lhstack.text.component

import com.intellij.openapi.Disposable
import com.intellij.openapi.editor.EditorFactory
import com.intellij.openapi.editor.colors.EditorColorsManager
import com.intellij.openapi.editor.ex.EditorEx
import com.intellij.openapi.fileTypes.FileType
import com.intellij.openapi.project.Project
import com.intellij.ui.LanguageTextField
import com.intellij.util.ui.JBUI
import java.awt.BorderLayout
import javax.swing.JPanel

/**
 * 多行文本编辑器组件，支持语法高亮
 */
class MultiLanguageTextField(
    private val fileType: FileType,
    private val project: Project,
    initialText: String = "",
    private val isViewer: Boolean = false
) : JPanel(BorderLayout()), Disposable {

    private val languageTextField: LanguageTextField
    
    var text: String
        get() = languageTextField.text
        set(value) { languageTextField.text = value }
    
    val document get() = languageTextField.document
    
    init {
        border = JBUI.Borders.customLine(JBUI.CurrentTheme.CustomFrameDecorations.separatorForeground(), 1)
        
        languageTextField = object : LanguageTextField(
            fileType.let { 
                com.intellij.lang.Language.findLanguageByID("TEXT") 
                    ?: com.intellij.lang.Language.ANY 
            },
            project,
            initialText,
            false
        ) {
            override fun createEditor(): EditorEx {
                val editor = super.createEditor()
                configureEditor(editor)
                return editor
            }
        }
        
        add(languageTextField, BorderLayout.CENTER)
    }

    private fun configureEditor(editor: EditorEx) {
        editor.settings.apply {
            isLineNumbersShown = true
            isWhitespacesShown = false
            isLineMarkerAreaShown = false
            isFoldingOutlineShown = false
            additionalLinesCount = 1
            additionalColumnsCount = 1
            isUseSoftWraps = true
            isCaretRowShown = true
            isRightMarginShown = false
            isShowIntentionBulb = false
        }
        
        // 使用当前主题的配色
        editor.colorsScheme = EditorColorsManager.getInstance().globalScheme
        editor.setVerticalScrollbarVisible(true)
        editor.setHorizontalScrollbarVisible(true)
        editor.setBorder(JBUI.Borders.empty(2))
        editor.backgroundColor = EditorColorsManager.getInstance().globalScheme.defaultBackground
    }

    override fun dispose() {
        languageTextField.editor?.let { 
            EditorFactory.getInstance().releaseEditor(it) 
        }
    }
}
