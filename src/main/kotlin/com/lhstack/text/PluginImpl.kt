package com.lhstack.text

import cn.hutool.core.text.csv.CsvUtil
import cn.hutool.poi.excel.ExcelUtil
import com.intellij.icons.AllIcons
import com.intellij.notification.Notification
import com.intellij.notification.NotificationType
import com.intellij.notification.Notifications
import com.intellij.openapi.Disposable
import com.intellij.openapi.fileChooser.FileChooser
import com.intellij.openapi.fileChooser.FileChooserDescriptorFactory
import com.intellij.openapi.fileTypes.PlainTextFileType
import com.intellij.openapi.project.Project
import com.intellij.openapi.ui.Messages
import com.intellij.openapi.ui.SimpleToolWindowPanel
import com.intellij.openapi.util.Disposer
import com.intellij.ui.JBSplitter
import com.lhstack.text.component.MultiLanguageTextField
import com.lhstack.text.component.SpelExpressionTextField
import com.lhstack.tools.plugins.Helper
import com.lhstack.tools.plugins.IPlugin
import io.ktor.utils.io.core.*
import org.apache.commons.codec.binary.Hex
import org.apache.commons.lang.StringEscapeUtils
import org.springframework.expression.EvaluationContext
import org.springframework.expression.spel.standard.SpelExpressionParser
import org.springframework.expression.spel.support.StandardEvaluationContext
import org.springframework.util.DigestUtils
import java.awt.BorderLayout
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.io.InputStreamReader
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.*
import java.util.Base64
import javax.swing.*
import kotlin.io.use
import kotlin.streams.toList
import kotlin.text.toByteArray

object Constants {
    const val DEFAULT_SPLITTER = "\\n"
    const val DEFAULT_EXPRESSION = "fillSingleQuote(#value)"
    const val DEFAULT_JOINER = ","
    const val SPLITTER_TOOLTIP = "分隔符，默认\\n换行分隔，支持转义字符如\\t制表符"
    const val EXPRESSION_TOOLTIP = """SpEL表达式，#value为当前值，#index为行号(从0开始)
常用函数: md5, sha256, base64, hex, urlEncode, fillSingleQuote, uuid, now, camelCase等
按Ctrl+Space显示代码提示，点击?查看完整帮助"""
    const val JOINER_TOOLTIP = "连接符，默认逗号，支持转义字符如\\n换行"
    const val SKIP_FIRST_ROW_TITLE = "是否跳过第一行(通常为表头)"
    const val SKIP_FIRST_ROW_CONFIRM = "跳过"
    const val SKIP_FIRST_ROW_CANCEL = "不跳过"
    const val INPUT_REQUIRED_MESSAGE = "请输入要处理的内容"
}

object Func {
    fun md5(value: String) = DigestUtils.md5DigestAsHex(value.toByteArray(StandardCharsets.UTF_8))
    
    fun sha1(value: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-1")
        val hashBytes = digest.digest(value.toByteArray(StandardCharsets.UTF_8))
        return hashBytes.joinToString("") { "%02x".format(it) }
    }
    
    fun sha256(value: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        val hashBytes = digest.digest(value.toByteArray(StandardCharsets.UTF_8))
        return hashBytes.joinToString("") { "%02x".format(it) }
    }
    
    fun sha512(value: String): String {
        val digest = java.security.MessageDigest.getInstance("SHA-512")
        val hashBytes = digest.digest(value.toByteArray(StandardCharsets.UTF_8))
        return hashBytes.joinToString("") { "%02x".format(it) }
    }

    fun hex(value: String) = Hex.encodeHexString(value.toByteArray(StandardCharsets.UTF_8))
    
    fun unhex(value: String): String = try {
        String(Hex.decodeHex(value.toCharArray()), StandardCharsets.UTF_8)
    } catch (e: Exception) {
        "[解码失败: ${e.message}]"
    }
    
    fun base64(value: String) = Base64.getEncoder().encodeToString(value.toByteArray(StandardCharsets.UTF_8))
    
    fun base64Decode(value: String): String = try {
        String(Base64.getDecoder().decode(value), StandardCharsets.UTF_8)
    } catch (e: Exception) {
        "[解码失败: ${e.message}]"
    }
    
    fun urlEncode(value: String) = URLEncoder.encode(value, StandardCharsets.UTF_8.toString())
    
    fun urlDecode(value: String): String = try {
        URLDecoder.decode(value, StandardCharsets.UTF_8.toString())
    } catch (e: Exception) {
        "[解码失败: ${e.message}]"
    }

    fun fillSingleQuote(value: String) = "'${value}'"
    
    fun fillDoubleQuote(value: String) = "\"${value}\""

    fun fillQuote(value: String, quote: String) = "${quote}${value}${quote}"
    
    fun prefix(value: String, pre: String) = "${pre}${value}"
    
    fun suffix(value: String, suf: String) = "${value}${suf}"
    
    fun wrap(value: String, left: String, right: String) = "${left}${value}${right}"
    
    fun uuid() = UUID.randomUUID().toString()
    
    fun uuidShort() = UUID.randomUUID().toString().replace("-", "")
    
    fun timestamp() = System.currentTimeMillis()
    
    @JvmOverloads
    fun now(pattern: String = "yyyy-MM-dd HH:mm:ss") = SimpleDateFormat(pattern).format(Date())
    
    fun formatDate(value: Any, pattern: String): String {
        val dateFormat = SimpleDateFormat(pattern)
        return when (value) {
            is Long -> dateFormat.format(Date(value))
            is Date -> dateFormat.format(value)
            is String -> {
                try {
                    val longValue = value.toLongOrNull()
                    if (longValue != null) {
                        dateFormat.format(Date(longValue))
                    } else {
                        dateFormat.format(SimpleDateFormat("yyyy-MM-dd HH:mm:ss").parse(value))
                    }
                } catch (e: Exception) {
                    "[日期格式化失败: ${e.message}]"
                }
            }
            else -> value.toString()
        }
    }
    
    fun random() = Math.random()
    
    fun randomInt(max: Int) = (Math.random() * max).toInt()
    
    fun randomRange(min: Int, max: Int) = min + (Math.random() * (max - min)).toInt()
    
    fun escape(value: String) = StringEscapeUtils.escapeJava(value)
    
    fun unescape(value: String) = StringEscapeUtils.unescapeJava(value)
    
    fun escapeHtml(value: String) = StringEscapeUtils.escapeHtml(value)
    
    fun unescapeHtml(value: String) = StringEscapeUtils.unescapeHtml(value)
    
    fun escapeXml(value: String) = StringEscapeUtils.escapeXml(value)
    
    fun unescapeXml(value: String) = StringEscapeUtils.unescapeXml(value)
    
    fun repeat(value: String, times: Int) = value.repeat(times)
    
    fun reverse(value: String) = value.reversed()
    
    fun capitalize(value: String) = value.replaceFirstChar { it.uppercase() }
    
    fun camelCase(value: String): String {
        return value.split(Regex("[_\\-\\s]+"))
            .mapIndexed { index, word -> 
                if (index == 0) word.lowercase() 
                else word.replaceFirstChar { it.uppercase() }
            }
            .joinToString("")
    }
    
    fun snakeCase(value: String): String {
        return value.replace(Regex("([a-z])([A-Z])"), "$1_$2")
            .replace(Regex("[\\s\\-]+"), "_")
            .lowercase()
    }
    
    fun kebabCase(value: String): String {
        return value.replace(Regex("([a-z])([A-Z])"), "$1-$2")
            .replace(Regex("[\\s_]+"), "-")
            .lowercase()
    }
    
    @JvmOverloads
    fun padLeft(value: String, length: Int, char: Char = ' ') = value.padStart(length, char)
    
    @JvmOverloads
    fun padRight(value: String, length: Int, char: Char = ' ') = value.padEnd(length, char)
    
    @JvmOverloads
    fun truncate(value: String, maxLength: Int, suffix: String = "...") = 
        if (value.length > maxLength) value.take(maxLength - suffix.length) + suffix else value
    
    fun ifEmpty(value: String, defaultValue: String) = value.ifEmpty { defaultValue }
    
    fun ifBlank(value: String, defaultValue: String) = value.ifBlank { defaultValue }
    
    fun len(value: String) = value.length
    
    fun index(value: String, index: Int) = value.getOrNull(index)?.toString() ?: ""
}

class PluginImpl : IPlugin {

    companion object {
        val CACHE = mutableMapOf<String, JComponent>()
        val DISPOSERS = mutableMapOf<String, Disposable>()
        val PARSER = SpelExpressionParser()
    }

    override fun pluginIcon(): Icon = Helper.findIcon("pluginIcon.svg", PluginImpl::class.java)

    override fun pluginTabIcon(): Icon = Helper.findIcon("pluginTabIcon.svg", PluginImpl::class.java)

    override fun closeProject(project: Project) {
        DISPOSERS.remove(project.locationHash)?.let {
            Disposer.dispose(it)
        }
    }

    override fun createPanel(project: Project): JComponent {
        return CACHE.computeIfAbsent(project.locationHash) {
            val disposable = Disposer.newDisposable()
            DISPOSERS[project.locationHash] = disposable
            SimpleToolWindowPanel(false).apply {
                this.setContent(createSplitterPanel(project, disposable))
            }
        }
    }

    private fun createSplitterPanel(project: Project, disposable: Disposable): JBSplitter {
        return JBSplitter(true).apply {
            val input = MultiLanguageTextField(PlainTextFileType.INSTANCE, project, "", true)
            val output = MultiLanguageTextField(PlainTextFileType.INSTANCE, project, "", true)
            Disposer.register(disposable, input)
            Disposer.register(disposable, output)

            firstComponent = createInputPanel(project, input)
            secondComponent = createOutputPanel(project, input, output).also { panel ->
                // 注册 ExpressionTextField 的 disposable
                val expressionField = findExpressionTextField(panel)
                expressionField?.let { Disposer.register(disposable, it) }
            }
            dividerWidth = 1

            addComponentListener(object : ComponentAdapter() {
                override fun componentResized(e: ComponentEvent?) {
                    proportion = 0.5f
                }
            })
        }
    }

    private fun findExpressionTextField(container: java.awt.Container): SpelExpressionTextField? {
        for (i in 0 until container.componentCount) {
            val component = container.getComponent(i)
            when (component) {
                is SpelExpressionTextField -> return component
                is java.awt.Container -> {
                    val found = findExpressionTextField(component)
                    if (found != null) return found
                }
            }
        }
        return null
    }

    private fun createInputPanel(project: Project, input: MultiLanguageTextField): JPanel {
        return JPanel(BorderLayout()).apply {
            border = com.intellij.util.ui.JBUI.Borders.empty(4)
            
            // 顶部工具栏
            add(JPanel(BorderLayout()).apply {
                border = com.intellij.util.ui.JBUI.Borders.emptyBottom(4)
                
                add(JLabel("输入").apply {
                    font = font.deriveFont(java.awt.Font.BOLD)
                    foreground = com.intellij.util.ui.JBUI.CurrentTheme.Label.foreground()
                }, BorderLayout.WEST)
                
                add(JPanel().apply {
                    layout = java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 4, 0)
                    isOpaque = false
                    
                    add(createToolButton("导入", AllIcons.Actions.Download, "从文件导入(txt/csv/xlsx)") {
                        handleFileImport(project, input)
                    })
                    add(createToolButton("清空", AllIcons.Actions.GC, "清空输入内容") {
                        input.text = ""
                    })
                }, BorderLayout.EAST)
            }, BorderLayout.NORTH)
            
            add(input, BorderLayout.CENTER)
        }
    }
    
    private fun createToolButton(text: String, icon: Icon, tooltip: String, action: () -> Unit): JButton {
        return JButton(text, icon).apply {
            toolTipText = tooltip
            isFocusable = false
            putClientProperty("JButton.buttonType", "toolBarButton")
            addActionListener { action() }
        }
    }

    private fun createOutputPanel(project: Project, input: MultiLanguageTextField, output: MultiLanguageTextField): JPanel {
        val splitterTextField = com.intellij.ui.components.JBTextField(Constants.DEFAULT_SPLITTER).apply {
            toolTipText = Constants.SPLITTER_TOOLTIP
            columns = 6
            emptyText.text = "分隔符"
        }
        val mapTextField = SpelExpressionTextField(project, Constants.DEFAULT_EXPRESSION).apply { 
            toolTipText = Constants.EXPRESSION_TOOLTIP 
        }
        val joinTextField = com.intellij.ui.components.JBTextField(Constants.DEFAULT_JOINER).apply {
            toolTipText = Constants.JOINER_TOOLTIP
            columns = 6
            emptyText.text = "连接符"
        }

        return JPanel(BorderLayout()).apply {
            border = com.intellij.util.ui.JBUI.Borders.empty(4)
            add(createControlPanel(splitterTextField, mapTextField, joinTextField, input, output), BorderLayout.NORTH)
            add(output, BorderLayout.CENTER)
            add(createOutputToolbar(output), BorderLayout.SOUTH)
        }
    }

    private fun createOutputToolbar(output: MultiLanguageTextField): JPanel {
        val lineCountLabel = JLabel("0")
        
        // 监听输出变化更新行数
        output.document.addDocumentListener(object : com.intellij.openapi.editor.event.DocumentListener {
            override fun documentChanged(event: com.intellij.openapi.editor.event.DocumentEvent) {
                val text = output.text
                val count = if (text.isBlank()) 0 else text.split("\n").size
                lineCountLabel.text = count.toString()
            }
        })
        
        return JPanel(BorderLayout()).apply {
            border = com.intellij.util.ui.JBUI.Borders.emptyTop(4)
            
            add(JPanel().apply {
                layout = java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 4, 0)
                isOpaque = false
                
                add(createToolButton("复制", AllIcons.Actions.Copy, "复制结果到剪贴板") {
                    val text = output.text
                    if (text.isNotBlank()) {
                        val clipboard = java.awt.Toolkit.getDefaultToolkit().systemClipboard
                        clipboard.setContents(java.awt.datatransfer.StringSelection(text), null)
                        Notifications.Bus.notify(
                            Notification("", "已复制到剪贴板", NotificationType.INFORMATION)
                        )
                    } else {
                        Notifications.Bus.notify(
                            Notification("", "没有可复制的内容", NotificationType.WARNING)
                        )
                    }
                })
                add(createToolButton("清空", AllIcons.Actions.GC, "清空输出内容") {
                    output.text = ""
                })
            }, BorderLayout.WEST)
            
            add(JPanel().apply {
                layout = java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 4, 0)
                isOpaque = false
                add(JLabel("行数:").apply { 
                    foreground = com.intellij.util.ui.JBUI.CurrentTheme.Label.disabledForeground() 
                })
                add(lineCountLabel.apply {
                    foreground = com.intellij.util.ui.JBUI.CurrentTheme.Label.foreground()
                })
            }, BorderLayout.EAST)
        }
    }

    private fun createControlPanel(
        splitterTextField: JTextField,
        mapTextField: SpelExpressionTextField,
        joinTextField: JTextField,
        input: MultiLanguageTextField,
        output: MultiLanguageTextField
    ): JPanel {
        return JPanel().apply {
            layout = java.awt.GridBagLayout()
            border = com.intellij.util.ui.JBUI.Borders.emptyBottom(6)
            val gbc = java.awt.GridBagConstraints().apply {
                insets = com.intellij.util.ui.JBUI.insets(2)
                anchor = java.awt.GridBagConstraints.WEST
                fill = java.awt.GridBagConstraints.HORIZONTAL
            }
            
            // 分隔符
            gbc.gridx = 0; gbc.gridy = 0; gbc.weightx = 0.0
            add(createFieldLabel("分隔符"), gbc)
            gbc.gridx = 1; gbc.weightx = 0.1
            add(splitterTextField, gbc)
            
            // 转换表达式
            gbc.gridx = 2; gbc.weightx = 0.0
            add(createFieldLabel("转换"), gbc)
            gbc.gridx = 3; gbc.weightx = 0.6
            add(mapTextField, gbc)
            
            // 连接符
            gbc.gridx = 4; gbc.weightx = 0.0
            add(createFieldLabel("连接"), gbc)
            gbc.gridx = 5; gbc.weightx = 0.1
            add(joinTextField, gbc)
            
            // 帮助按钮
            gbc.gridx = 6; gbc.weightx = 0.0; gbc.fill = java.awt.GridBagConstraints.NONE
            add(createHelpButton(), gbc)
            
            // 处理按钮
            gbc.gridx = 7
            add(createProcessButton(splitterTextField, mapTextField, joinTextField, input, output), gbc)
        }
    }
    
    private fun createFieldLabel(text: String): JLabel {
        return JLabel("$text:").apply {
            foreground = com.intellij.util.ui.JBUI.CurrentTheme.Label.foreground()
            border = com.intellij.util.ui.JBUI.Borders.emptyRight(4)
        }
    }

    private fun createHelpButton(): JButton {
        return JButton(AllIcons.Actions.Help).apply {
            toolTipText = "表达式帮助"
            isFocusable = false
            putClientProperty("JButton.buttonType", "toolBarButton")
            addActionListener { showExpressionHelp() }
        }
    }

    private fun showExpressionHelp() {
        val helpText = """
            <html>
            <h3>SpEL表达式使用说明</h3>
            <p><b>基本用法：</b></p>
            <ul>
                <li><code>#value</code> - 当前处理的值</li>
                <li><code>Ctrl+Space</code> - 显示代码提示</li>
                <li>输入 <code>#</code> 或 <code>.</code> 自动触发提示</li>
            </ul>
            
            <p><b>加密哈希函数：</b></p>
            <ul>
                <li><code>md5(#value)</code> - MD5加密</li>
                <li><code>sha1(#value)</code> / <code>sha256(#value)</code> / <code>sha512(#value)</code> - SHA系列加密</li>
            </ul>
            
            <p><b>编码解码函数：</b></p>
            <ul>
                <li><code>hex(#value)</code> / <code>unhex(#value)</code> - 十六进制编码/解码</li>
                <li><code>base64(#value)</code> / <code>base64Decode(#value)</code> - Base64编码/解码</li>
                <li><code>urlEncode(#value)</code> / <code>urlDecode(#value)</code> - URL编码/解码</li>
                <li><code>escape(#value)</code> / <code>unescape(#value)</code> - Java转义/反转义</li>
                <li><code>escapeHtml(#value)</code> / <code>unescapeHtml(#value)</code> - HTML转义/反转义</li>
                <li><code>escapeXml(#value)</code> / <code>unescapeXml(#value)</code> - XML转义/反转义</li>
            </ul>
            
            <p><b>字符串包装函数：</b></p>
            <ul>
                <li><code>fillSingleQuote(#value)</code> - 添加单引号 'value'</li>
                <li><code>fillDoubleQuote(#value)</code> - 添加双引号 "value"</li>
                <li><code>fillQuote(#value, "q")</code> - 添加指定引号</li>
                <li><code>prefix(#value, "pre")</code> / <code>suffix(#value, "suf")</code> - 添加前缀/后缀</li>
                <li><code>wrap(#value, "[", "]")</code> - 左右包围</li>
            </ul>
            
            <p><b>生成函数：</b></p>
            <ul>
                <li><code>uuid()</code> / <code>uuidShort()</code> - 生成UUID/无横线UUID</li>
                <li><code>timestamp()</code> - 获取当前时间戳</li>
                <li><code>now("yyyy-MM-dd HH:mm:ss")</code> - 当前时间格式化</li>
                <li><code>random()</code> - 随机数(0-1)</li>
                <li><code>randomInt(100)</code> - 随机整数(0-max)</li>
                <li><code>randomRange(1, 100)</code> - 随机整数(min-max)</li>
            </ul>
            
            <p><b>字符串处理函数：</b></p>
            <ul>
                <li><code>repeat(#value, 3)</code> - 重复字符串</li>
                <li><code>reverse(#value)</code> - 反转字符串</li>
                <li><code>capitalize(#value)</code> - 首字母大写</li>
                <li><code>camelCase(#value)</code> - 转驼峰命名</li>
                <li><code>snakeCase(#value)</code> - 转下划线命名</li>
                <li><code>kebabCase(#value)</code> - 转短横线命名</li>
                <li><code>padLeft(#value, 10, '0')</code> / <code>padRight(#value, 10, ' ')</code> - 左/右填充</li>
                <li><code>truncate(#value, 10)</code> - 截断字符串</li>
                <li><code>ifEmpty(#value, "默认值")</code> / <code>ifBlank(#value, "默认值")</code> - 空值替换</li>
            </ul>
            
            <p><b>字符串方法：</b></p>
            <ul>
                <li><code>#value.toUpperCase()</code> / <code>#value.toLowerCase()</code> - 大小写转换</li>
                <li><code>#value.trim()</code> - 去除空格</li>
                <li><code>#value.length()</code> - 获取长度</li>
                <li><code>#value.substring(0, 5)</code> - 截取子串</li>
                <li><code>#value.replace("old", "new")</code> - 替换</li>
                <li><code>#value.replaceAll("\\s+", " ")</code> - 正则替换</li>
            </ul>
            
            <p><b>示例：</b></p>
            <ul>
                <li><code>'prefix_' + #value</code> - 添加前缀</li>
                <li><code>#value.length() > 5 ? #value : 'short'</code> - 条件处理</li>
                <li><code>base64(md5(#value))</code> - 组合使用函数</li>
                <li><code>camelCase(#value.trim())</code> - 清理并转驼峰</li>
                <li><code>ifEmpty(#value, uuid())</code> - 空值生成UUID</li>
            </ul>
            </html>
        """.trimIndent()
        
        JOptionPane.showMessageDialog(
            null,
            helpText,
            "表达式帮助",
            JOptionPane.INFORMATION_MESSAGE
        )
    }

    private fun createProcessButton(
        splitterTextField: JTextField,
        mapTextField: SpelExpressionTextField,
        joinTextField: JTextField,
        input: MultiLanguageTextField,
        output: MultiLanguageTextField
    ): JButton {
        return JButton("处理", AllIcons.Actions.Execute).apply {
            putClientProperty("JButton.buttonType", "gradient")
            isFocusable = false
            addActionListener {
                val text = input.text
                if (text.isNotBlank()) {
                    try {
                        val splitStr = StringEscapeUtils.unescapeJava(splitterTextField.text)
                        val expressionText = mapTextField.text.trim()
                        
                        if (expressionText.isEmpty()) {
                            Notifications.Bus.notify(
                                Notification("", "请输入转换表达式", NotificationType.WARNING)
                            )
                            return@addActionListener
                        }
                        
                        // 预编译表达式，避免重复解析
                        val expression = try {
                            PARSER.parseExpression(expressionText)
                        } catch (e: Exception) {
                            output.text = "表达式语法错误: ${e.message}"
                            return@addActionListener
                        }
                        
                        val results = mutableListOf<String>()
                        val errors = mutableListOf<String>()
                        
                        text.split(splitStr).filter { it.isNotBlank() }.forEachIndexed { index, item ->
                            try {
                                val context = StandardEvaluationContext(Func)
                                context.setVariable("value", item.trim())
                                context.setVariable("index", index)
                                val result = expression.getValue(context)?.toString() ?: "null"
                                results.add(result)
                            } catch (e: Exception) {
                                errors.add("行${index + 1}: ${e.message}")
                                results.add("[错误: ${e.message}]")
                            }
                        }
                        
                        val joinStr = StringEscapeUtils.unescapeJava(joinTextField.text)
                        output.text = results.joinToString(joinStr)
                        
                        // 如果有错误，显示通知
                        if (errors.isNotEmpty()) {
                            Notifications.Bus.notify(
                                Notification(
                                    "",
                                    "处理完成，但有 ${errors.size} 个错误",
                                    NotificationType.WARNING
                                )
                            )
                        }
                    } catch (e: Throwable) {
                        handleProcessingError(output, e)
                    }
                } else {
                    Notifications.Bus.notify(
                        Notification(
                            "",
                            Constants.INPUT_REQUIRED_MESSAGE,
                            NotificationType.WARNING
                        )
                    )
                }
            }
        }
    }

    private fun handleFileImport(project: Project, input: MultiLanguageTextField) {
        val fileDescriptor = FileChooserDescriptorFactory.createSingleFileDescriptor()
        fileDescriptor.withFileFilter {
            when {
                it.fileType == PlainTextFileType.INSTANCE -> true
                it.name.endsWith(".xlsx") -> true
                it.name.endsWith(".csv") -> true
                else -> false
            }
        }
        FileChooser.chooseFile(fileDescriptor, project, null) { file ->
            when {
                file.fileType == PlainTextFileType.INSTANCE -> {
                    input.text = file.inputStream.use { stream ->
                        String(stream.readAllBytes(), StandardCharsets.UTF_8)
                    }
                }
                file.name.endsWith(".csv") -> {
                    handleCsvImport(project, file, input)
                }
                file.name.endsWith(".xlsx") -> {
                    handleExcelImport(project, file, input)
                }
            }
        }
    }

    private fun handleCsvImport(project: Project, file: com.intellij.openapi.vfs.VirtualFile, input: MultiLanguageTextField) {
        val skipFirstRow = showSkipFirstRowDialog(project)
        file.inputStream.use { stream ->
            InputStreamReader(stream).use { reader ->
                try {
                    val csvData = CsvUtil.getReader().read(reader)
                    val dataList = csvData.toList()
                    val processedData = if (skipFirstRow) dataList.drop(1) else dataList
                    input.text = processedData.joinToString("\n") { row ->
                        row.rawList.joinToString(" ")
                    }
                } catch (e: Throwable) {
                    logError(project, e)
                }
            }
        }
    }

    private fun handleExcelImport(project: Project, file: com.intellij.openapi.vfs.VirtualFile, input: MultiLanguageTextField) {
        file.inputStream.use { stream ->
            try {
                val skipFirstRow = showSkipFirstRowDialog(project)
                var text = ExcelUtil.getReader(stream).readAsText(false)
                if (skipFirstRow) {
                    text = text.split("\n").drop(1).joinToString("\n")
                }
                input.text = text
            } catch (e: Throwable) {
                logError(project, e)
            }
        }
    }

    private fun showSkipFirstRowDialog(project: Project): Boolean {
        return Messages.showOkCancelDialog(
            project,
            Constants.SKIP_FIRST_ROW_TITLE,
            "提示",
            Constants.SKIP_FIRST_ROW_CONFIRM,
            Constants.SKIP_FIRST_ROW_CANCEL,
            AllIcons.Actions.Checked
        ) == Messages.OK
    }

    private fun logError(project: Project, e: Throwable) {
        Helper.getSysLogger(project.locationHash)
            .info(e.message + "\n" + e.stackTrace.joinToString("\n") { err -> err.toString() })
    }

    private fun handleProcessingError(output: MultiLanguageTextField, e: Throwable) {
        output.text = e.message + "\n" + e.stackTrace.joinToString("\n") { it.toString() }
    }

    override fun pluginName(): String = "文本处理"

    override fun pluginDesc(): String = "文本处理"

    override fun pluginVersion(): String = "0.0.3"
}