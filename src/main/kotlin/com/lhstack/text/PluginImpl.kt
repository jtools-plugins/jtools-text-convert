package com.lhstack.text

import cn.hutool.core.text.csv.CsvUtil
import cn.hutool.poi.excel.ExcelUtil
import com.fasterxml.jackson.core.type.TypeReference
import com.fasterxml.jackson.databind.ObjectMapper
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
import com.intellij.ui.JBColor
import com.intellij.ui.JBSplitter
import com.lhstack.text.component.MultiLanguageTextField
import com.lhstack.text.component.SpelExpressionTextField
import com.lhstack.tools.plugins.FunctionCalling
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
import javax.swing.BorderFactory
import java.awt.Dimension
import kotlin.io.use
import kotlin.streams.toList
import kotlin.text.toByteArray

object Constants {
    const val DEFAULT_SPLITTER = "\\n"
    const val DEFAULT_EXPRESSION = "fillSingleQuote(#value)"
    const val DEFAULT_JOINER = ", "
    const val SPLITTER_TOOLTIP = "分隔符，默认\\n换行分隔，支持转义字符如\\t制表符"
    const val EXPRESSION_TOOLTIP = """SpEL表达式，#value为当前值，#index为行号(从0开始)
常用函数: md5, sha256, base64, hex, urlEncode, fillSingleQuote, uuid, now, camelCase等
按Ctrl+Space显示代码提示，点击?查看完整帮助"""
    const val JOINER_TOOLTIP = "连接符，默认逗号+空格，支持转义字符如\\n换行"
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

    fun unicodeEncode(value: String): String {
        return value.map { ch -> "\\u%04X".format(ch.code) }.joinToString("")
    }

    fun unicodeDecode(value: String): String {
        return Regex("""\\u([0-9a-fA-F]{4})""").replace(value) { match ->
            val code = match.groupValues[1].toInt(16)
            code.toChar().toString()
        }
    }
    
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
        val JSON_MAPPER = ObjectMapper()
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

    override fun functionCallings(project: Project): List<FunctionCalling?>? {
        return listOf(
            createTransformFunctionCalling(),
            createApplyFunctionCalling(),
            createFunctionListCalling()
        )
    }

    private fun createTransformFunctionCalling(): FunctionCalling {
        return object : FunctionCalling {
            override fun name(): String = "text_transform"

            override fun description(): String = "按分隔符拆分文本并执行SpEL表达式后再拼接输出。"

            override fun parameters(): String = """
                {
                  "type": "object",
                  "properties": {
                    "input": { "type": "string", "description": "待处理文本" },
                    "splitter": { "type": "string", "description": "分隔符，支持转义，默认\\\\n", "default": "\\\\n" },
                    "joiner": { "type": "string", "description": "连接符，支持转义，默认逗号+空格", "default": ", " },
                    "expression": { "type": "string", "description": "SpEL表达式，支持#value/#index。示例: md5(#value), fillSingleQuote(#value), #value + '_' + #index", "default": "fillSingleQuote(#value)" },
                    "skipBlank": { "type": "boolean", "description": "是否忽略空行，默认true", "default": true }
                  },
                  "required": ["input"]
                }
            """.trimIndent()

            override fun call(var1: String): String {
                val args = try {
                    JSON_MAPPER.readValue(var1, object : TypeReference<Map<String, Any?>>() {})
                } catch (e: Exception) {
                    return errorJson("参数解析失败: ${e.message}")
                }

                val input = args["input"] as? String
                    ?: return errorJson("参数缺失: input")
                val splitterRaw = (args["splitter"] as? String) ?: Constants.DEFAULT_SPLITTER
                val joinerRaw = (args["joiner"] as? String) ?: Constants.DEFAULT_JOINER
                val expressionText = ((args["expression"] as? String) ?: Constants.DEFAULT_EXPRESSION).trim()
                val skipBlank = parseBoolean(args["skipBlank"], true)

                val splitStr = StringEscapeUtils.unescapeJava(splitterRaw)
                val joinStr = StringEscapeUtils.unescapeJava(joinerRaw)

                val expression = try {
                    PARSER.parseExpression(expressionText)
                } catch (e: Exception) {
                    return errorJson("表达式语法错误: ${e.message}")
                }

                val results = mutableListOf<String>()
                val errors = mutableListOf<String>()
                val items = input.split(splitStr).let { list ->
                    if (skipBlank) list.filter { it.isNotBlank() } else list
                }
                items.forEachIndexed { index, item ->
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

                return JSON_MAPPER.writeValueAsString(
                    mapOf(
                        "result" to results.joinToString(joinStr),
                        "errorCount" to errors.size,
                        "errors" to errors
                    )
                )
            }
        }
    }

    private fun createFunctionListCalling(): FunctionCalling {
        return object : FunctionCalling {
            override fun name(): String = "text_function_list"

            override fun description(): String = "返回可用的SpEL变量与内置函数清单，并说明用法。"

            override fun parameters(): String = """{ "type": "object", "properties": {} }"""

            override fun call(var1: String): String {
                return JSON_MAPPER.writeValueAsString(
                    mapOf(
                        "variables" to listOf("#value", "#index"),
                        "usage" to "在SpEL表达式中使用函数，例如: md5(#value), fillSingleQuote(#value), #value + '_' + #index",
                        "functions" to listOf(
                            "md5(value)", "sha1(value)", "sha256(value)", "sha512(value)",
                            "hex(value)", "unhex(value)", "base64(value)", "base64Decode(value)",
                            "urlEncode(value)", "urlDecode(value)", "escape(value)", "unescape(value)",
                        "escapeHtml(value)", "unescapeHtml(value)", "escapeXml(value)", "unescapeXml(value)",
                        "unicodeEncode(value)", "unicodeDecode(value)",
                        "fillSingleQuote(value)", "fillDoubleQuote(value)", "fillQuote(value, quote)",
                        "prefix(value, pre)", "suffix(value, suf)", "wrap(value, left, right)",
                            "uuid()", "uuidShort()", "timestamp()", "now(pattern)", "formatDate(value, pattern)",
                            "random()", "randomInt(max)", "randomRange(min, max)",
                            "repeat(value, times)", "reverse(value)", "capitalize(value)",
                            "camelCase(value)", "snakeCase(value)", "kebabCase(value)",
                            "padLeft(value, length, char)", "padRight(value, length, char)",
                            "truncate(value, maxLength)", "ifEmpty(value, defaultValue)", "ifBlank(value, defaultValue)",
                            "len(value)", "index(value, index)"
                        )
                    )
                )
            }
        }
    }

    private fun createApplyFunctionCalling(): FunctionCalling {
        return object : FunctionCalling {
            override fun name(): String = "text_apply_function"

            override fun description(): String = "单独调用内置函数，对单值进行处理。"

            override fun parameters(): String = """
                {
                  "type": "object",
                  "properties": {
                    "function": { "type": "string", "description": "函数名，如 md5/sha256/camelCase/uuid。示例: md5" },
                    "value": { "type": "string", "description": "输入值（需要输入值的函数必填）。示例: hello" },
                    "args": {
                      "type": "array",
                      "items": { "type": "string" },
                      "description": "额外参数（按函数定义顺序）。示例: padLeft -> [\"3\",\"0\"], wrap -> [\"(\",\")\"]"
                    }
                  },
                  "required": ["function"]
                }
            """.trimIndent()

            override fun call(var1: String): String {
                val args = try {
                    JSON_MAPPER.readValue(var1, object : TypeReference<Map<String, Any?>>() {})
                } catch (e: Exception) {
                    return errorJson("参数解析失败: ${e.message}")
                }

                val name = (args["function"] as? String)?.trim()?.lowercase()
                    ?: return errorJson("参数缺失: function")
                val value = (args["value"] as? String)
                val extra = when (val raw = args["args"]) {
                    is List<*> -> raw.mapNotNull { it?.toString() }
                    else -> emptyList()
                }

                return try {
                    val result = when (name) {
                        "md5" -> requireValue(value).let { Func.md5(it) }
                        "sha1" -> requireValue(value).let { Func.sha1(it) }
                        "sha256" -> requireValue(value).let { Func.sha256(it) }
                        "sha512" -> requireValue(value).let { Func.sha512(it) }
                        "hex" -> requireValue(value).let { Func.hex(it) }
                        "unhex" -> requireValue(value).let { Func.unhex(it) }
                        "base64" -> requireValue(value).let { Func.base64(it) }
                        "base64decode" -> requireValue(value).let { Func.base64Decode(it) }
                        "urlencode" -> requireValue(value).let { Func.urlEncode(it) }
                        "urldecode" -> requireValue(value).let { Func.urlDecode(it) }
                        "escape" -> requireValue(value).let { Func.escape(it) }
                        "unescape" -> requireValue(value).let { Func.unescape(it) }
                        "escapehtml" -> requireValue(value).let { Func.escapeHtml(it) }
                        "unescapehtml" -> requireValue(value).let { Func.unescapeHtml(it) }
                        "escapexml" -> requireValue(value).let { Func.escapeXml(it) }
                        "unescapexml" -> requireValue(value).let { Func.unescapeXml(it) }
                        "unicodeencode" -> requireValue(value).let { Func.unicodeEncode(it) }
                        "unicodedecode" -> requireValue(value).let { Func.unicodeDecode(it) }
                        "fillsinglequote" -> requireValue(value).let { Func.fillSingleQuote(it) }
                        "filldoublequote" -> requireValue(value).let { Func.fillDoubleQuote(it) }
                        "fillquote" -> requireValue(value).let { Func.fillQuote(it, requireArg(extra, 0, "quote")) }
                        "prefix" -> requireValue(value).let { Func.prefix(it, requireArg(extra, 0, "pre")) }
                        "suffix" -> requireValue(value).let { Func.suffix(it, requireArg(extra, 0, "suf")) }
                        "wrap" -> requireValue(value).let { Func.wrap(it, requireArg(extra, 0, "left"), requireArg(extra, 1, "right")) }
                        "uuid" -> Func.uuid()
                        "uuidshort" -> Func.uuidShort()
                        "timestamp" -> Func.timestamp().toString()
                        "now" -> Func.now(extra.firstOrNull() ?: "yyyy-MM-dd HH:mm:ss")
                        "formatdate" -> {
                            val pattern = requireArg(extra, 0, "pattern")
                            val input = value ?: return errorJson("参数缺失: value")
                            Func.formatDate(input, pattern)
                        }
                        "random" -> Func.random().toString()
                        "randomint" -> {
                            val max = parseInt(requireArg(extra, 0, "max")) ?: return errorJson("参数错误: max")
                            Func.randomInt(max).toString()
                        }
                        "randomrange" -> {
                            val min = parseInt(requireArg(extra, 0, "min")) ?: return errorJson("参数错误: min")
                            val max = parseInt(requireArg(extra, 1, "max")) ?: return errorJson("参数错误: max")
                            Func.randomRange(min, max).toString()
                        }
                        "repeat" -> {
                            val times = parseInt(requireArg(extra, 0, "times")) ?: return errorJson("参数错误: times")
                            Func.repeat(requireValue(value), times)
                        }
                        "reverse" -> requireValue(value).let { Func.reverse(it) }
                        "capitalize" -> requireValue(value).let { Func.capitalize(it) }
                        "camelcase" -> requireValue(value).let { Func.camelCase(it) }
                        "snakecase" -> requireValue(value).let { Func.snakeCase(it) }
                        "kebabcase" -> requireValue(value).let { Func.kebabCase(it) }
                        "padleft" -> {
                            val length = parseInt(requireArg(extra, 0, "length")) ?: return errorJson("参数错误: length")
                            val ch = extra.getOrNull(1)?.firstOrNull() ?: ' '
                            Func.padLeft(requireValue(value), length, ch)
                        }
                        "padright" -> {
                            val length = parseInt(requireArg(extra, 0, "length")) ?: return errorJson("参数错误: length")
                            val ch = extra.getOrNull(1)?.firstOrNull() ?: ' '
                            Func.padRight(requireValue(value), length, ch)
                        }
                        "truncate" -> {
                            val maxLen = parseInt(requireArg(extra, 0, "maxLength")) ?: return errorJson("参数错误: maxLength")
                            val suffix = extra.getOrNull(1) ?: "..."
                            Func.truncate(requireValue(value), maxLen, suffix)
                        }
                        "ifempty" -> requireValue(value).let { Func.ifEmpty(it, requireArg(extra, 0, "defaultValue")) }
                        "ifblank" -> requireValue(value).let { Func.ifBlank(it, requireArg(extra, 0, "defaultValue")) }
                        "len" -> requireValue(value).let { Func.len(it).toString() }
                        "index" -> {
                            val idx = parseInt(requireArg(extra, 0, "index")) ?: return errorJson("参数错误: index")
                            requireValue(value).let { Func.index(it, idx) }
                        }
                        else -> return errorJson("不支持的函数: $name")
                    }
                    JSON_MAPPER.writeValueAsString(mapOf("result" to result))
                } catch (e: IllegalArgumentException) {
                    errorJson(e.message ?: "参数错误")
                } catch (e: Exception) {
                    errorJson("调用失败: ${e.message}")
                }
            }
        }
    }

    private fun requireValue(value: String?): String {
        return value ?: throw IllegalArgumentException("参数缺失: value")
    }

    private fun requireArg(args: List<String>, index: Int, name: String): String {
        return args.getOrNull(index) ?: throw IllegalArgumentException("参数缺失: $name")
    }

    private fun parseInt(value: String?): Int? {
        return value?.toIntOrNull()
    }

    private fun parseBoolean(value: Any?, defaultValue: Boolean): Boolean {
        return when (value) {
            is Boolean -> value
            is String -> value.equals("true", ignoreCase = true)
            is Number -> value.toInt() != 0
            else -> defaultValue
        }
    }

    private fun errorJson(message: String): String {
        return JSON_MAPPER.writeValueAsString(mapOf("error" to message))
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

    private fun createCardPanel(): JPanel {
        return JPanel(BorderLayout()).apply {
            isOpaque = true
            background = JBColor(0xFBFCFE, 0x2B2D30)
            border = BorderFactory.createCompoundBorder(
                com.intellij.util.ui.JBUI.Borders.customLine(JBColor(0xE1E5EA, 0x3F4347), 1),
                com.intellij.util.ui.JBUI.Borders.empty(8)
            )
        }
    }

    private fun createSectionHeader(title: String, actions: JComponent? = null): JPanel {
        val titleLabel = JLabel(title).apply {
            font = font.deriveFont(java.awt.Font.BOLD, font.size2D + 1f)
            foreground = com.intellij.util.ui.JBUI.CurrentTheme.Label.foreground()
        }
        return JPanel(BorderLayout()).apply {
            isOpaque = false
            border = com.intellij.util.ui.JBUI.Borders.emptyBottom(6)
            add(titleLabel, BorderLayout.WEST)
            actions?.let { add(it, BorderLayout.EAST) }
        }
    }

    private fun createInputPanel(project: Project, input: MultiLanguageTextField): JPanel {
        return createCardPanel().apply {
            val actions = JPanel().apply {
                layout = java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 6, 0)
                isOpaque = false
                add(createToolButton("导入", AllIcons.Actions.Download, "从文件导入(txt/csv/xlsx)") {
                    handleFileImport(project, input)
                })
                add(createToolButton("清空", AllIcons.Actions.GC, "清空输入内容") {
                    input.text = ""
                })
            }
            add(createSectionHeader("输入", actions), BorderLayout.NORTH)
            add(input, BorderLayout.CENTER)
        }
    }
    
    private fun createToolButton(text: String, icon: Icon, tooltip: String, action: () -> Unit): JButton {
        return JButton(text, icon).apply {
            toolTipText = tooltip
            isFocusable = false
            iconTextGap = 4
            installButtonInteraction(this, ButtonKind.SECONDARY)
            addActionListener { action() }
        }
    }

    private enum class ButtonKind {
        PRIMARY,
        SECONDARY,
        TOOL
    }

    private data class ButtonPalette(
        val background: java.awt.Color,
        val hoverBackground: java.awt.Color,
        val pressedBackground: java.awt.Color,
        val border: java.awt.Color,
        val hoverBorder: java.awt.Color,
        val pressedBorder: java.awt.Color,
        val foreground: java.awt.Color,
        val disabledBackground: java.awt.Color,
        val disabledForeground: java.awt.Color
    )

    private fun buttonPalette(kind: ButtonKind): ButtonPalette {
        return when (kind) {
            ButtonKind.PRIMARY -> ButtonPalette(
                background = JBColor(0x2F6FED, 0x3B6DA8),
                hoverBackground = JBColor(0x3A7CFF, 0x4A7EBC),
                pressedBackground = JBColor(0x255AC8, 0x2F5A8C),
                border = JBColor(0x245BD6, 0x2B4F7A),
                hoverBorder = JBColor(0x2B66E0, 0x35619A),
                pressedBorder = JBColor(0x1F4FAE, 0x274A70),
                foreground = JBColor(0xFFFFFF, 0xF5F7FA),
                disabledBackground = JBColor(0xC7D3E6, 0x3A3E41),
                disabledForeground = JBColor(0xFFFFFF, 0xA7ABB0)
            )
            ButtonKind.SECONDARY -> ButtonPalette(
                background = JBColor(0xF5F7FA, 0x2B2D30),
                hoverBackground = JBColor(0xEEF2F6, 0x35393D),
                pressedBackground = JBColor(0xE3E7ED, 0x2F3337),
                border = JBColor(0xD7DCE2, 0x3F4347),
                hoverBorder = JBColor(0xC9CFD6, 0x4A4F54),
                pressedBorder = JBColor(0xBFC6CE, 0x3B4045),
                foreground = JBColor(0x2B2D30, 0xD7DAE0),
                disabledBackground = JBColor(0xF0F2F5, 0x2C2F33),
                disabledForeground = JBColor(0x9AA0A6, 0x7F8489)
            )
            ButtonKind.TOOL -> ButtonPalette(
                background = JBColor(0xF7F8FA, 0x2C2F33),
                hoverBackground = JBColor(0xEEF2F6, 0x3A3E41),
                pressedBackground = JBColor(0xE2E6EB, 0x35393D),
                border = JBColor(0xDDE1E6, 0x3F4347),
                hoverBorder = JBColor(0xCDD3DA, 0x4A4F54),
                pressedBorder = JBColor(0xC3CAD2, 0x3B4045),
                foreground = JBColor(0x2B2D30, 0xD7DAE0),
                disabledBackground = JBColor(0xF0F2F5, 0x2C2F33),
                disabledForeground = JBColor(0x9AA0A6, 0x7F8489)
            )
        }
    }

    private fun createButtonBorder(color: java.awt.Color, kind: ButtonKind): javax.swing.border.Border {
        val padding = when (kind) {
            ButtonKind.PRIMARY -> intArrayOf(3, 8, 3, 8)
            ButtonKind.SECONDARY -> intArrayOf(2, 6, 2, 6)
            ButtonKind.TOOL -> intArrayOf(1, 4, 1, 4)
        }
        return BorderFactory.createCompoundBorder(
            com.intellij.util.ui.JBUI.Borders.customLine(color, 1),
            com.intellij.util.ui.JBUI.Borders.empty(padding[0], padding[1], padding[2], padding[3])
        )
    }

    private fun setFixedHeight(component: JComponent, height: Int, allowWidthGrow: Boolean) {
        val size = component.preferredSize
        val newSize = Dimension(size.width, height)
        component.preferredSize = newSize
        component.minimumSize = newSize
        component.maximumSize = if (allowWidthGrow) Dimension(Int.MAX_VALUE, height) else newSize
    }

    private fun installButtonInteraction(button: JButton, kind: ButtonKind) {
        val palette = buttonPalette(kind)
        val normalBorder = createButtonBorder(palette.border, kind)
        val hoverBorder = createButtonBorder(palette.hoverBorder, kind)
        val pressedBorder = createButtonBorder(palette.pressedBorder, kind)

        fun applyState(background: java.awt.Color, foreground: java.awt.Color, border: javax.swing.border.Border) {
            button.background = background
            button.foreground = foreground
            button.border = border
        }

        button.isContentAreaFilled = true
        button.isOpaque = true
        button.isBorderPainted = true
        button.isRolloverEnabled = true
        button.cursor = java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR)
        if (kind == ButtonKind.PRIMARY) {
            button.font = button.font.deriveFont(java.awt.Font.BOLD)
        }

        val model = button.model
        val update = {
            when {
                !button.isEnabled -> applyState(palette.disabledBackground, palette.disabledForeground, normalBorder)
                model.isPressed -> applyState(palette.pressedBackground, palette.foreground, pressedBorder)
                model.isRollover -> applyState(palette.hoverBackground, palette.foreground, hoverBorder)
                else -> applyState(palette.background, palette.foreground, normalBorder)
            }
        }
        update()
        model.addChangeListener { update() }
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

        return createCardPanel().apply {
            val topPanel = JPanel().apply {
                layout = BoxLayout(this, BoxLayout.Y_AXIS)
                isOpaque = false
                add(createSectionHeader("输出"))
                add(createControlPanel(splitterTextField, mapTextField, joinTextField, input, output))
            }
            add(topPanel, BorderLayout.NORTH)
            add(output, BorderLayout.CENTER)
            add(createOutputToolbar(output), BorderLayout.SOUTH)
        }
    }

    private fun createOutputToolbar(output: MultiLanguageTextField): JPanel {
        val lineCountLabel = JLabel("0")
        lineCountLabel.font = lineCountLabel.font.deriveFont(lineCountLabel.font.size2D - 1f)
        lineCountLabel.isOpaque = true
        lineCountLabel.background = JBColor(0xEEF2F6, 0x35393D)
        lineCountLabel.foreground = JBColor(0x2B2D30, 0xD7DAE0)
        lineCountLabel.border = BorderFactory.createCompoundBorder(
            com.intellij.util.ui.JBUI.Borders.customLine(JBColor(0xD7DCE2, 0x3F4347), 1),
            com.intellij.util.ui.JBUI.Borders.empty(0, 6)
        )
        
        // 监听输出变化更新行数
        output.document.addDocumentListener(object : com.intellij.openapi.editor.event.DocumentListener {
            override fun documentChanged(event: com.intellij.openapi.editor.event.DocumentEvent) {
                val text = output.text
                val count = if (text.isBlank()) 0 else text.split("\n").size
                lineCountLabel.text = count.toString()
            }
        })
        
        return JPanel(BorderLayout()).apply {
            border = BorderFactory.createCompoundBorder(
                com.intellij.util.ui.JBUI.Borders.customLine(JBColor(0xE1E5EA, 0x3F4347), 1, 0, 0, 0),
                com.intellij.util.ui.JBUI.Borders.emptyTop(6)
            )
            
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
                    font = font.deriveFont(font.size2D - 1f)
                    foreground = com.intellij.util.ui.JBUI.CurrentTheme.Label.disabledForeground()
                })
                add(lineCountLabel)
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
            isOpaque = true
            background = JBColor(0xF7F9FB, 0x2C2F33)
            border = BorderFactory.createCompoundBorder(
                com.intellij.util.ui.JBUI.Borders.customLine(JBColor(0xE1E5EA, 0x3F4347), 1),
                com.intellij.util.ui.JBUI.Borders.empty(6, 8)
            )
            val gbc = java.awt.GridBagConstraints().apply {
                insets = com.intellij.util.ui.JBUI.insets(2, 4)
                anchor = java.awt.GridBagConstraints.WEST
                fill = java.awt.GridBagConstraints.HORIZONTAL
            }

            val helpButton = createHelpButton()
            val processButton = createProcessButton(splitterTextField, mapTextField, joinTextField, input, output)
            val baseHeight = listOf(splitterTextField, mapTextField, joinTextField).maxOf { it.preferredSize.height }
            setFixedHeight(splitterTextField, baseHeight, true)
            setFixedHeight(mapTextField, baseHeight, true)
            setFixedHeight(joinTextField, baseHeight, true)
            setFixedHeight(helpButton, baseHeight, false)
            setFixedHeight(processButton, baseHeight, false)
            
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
            add(helpButton, gbc)
            
            // 处理按钮
            gbc.gridx = 7
            add(processButton, gbc)
        }
    }
    
    private fun createFieldLabel(text: String): JLabel {
        return JLabel("$text:").apply {
            font = font.deriveFont(font.size2D - 1f)
            foreground = com.intellij.util.ui.JBUI.CurrentTheme.Label.foreground()
            border = com.intellij.util.ui.JBUI.Borders.emptyRight(4)
        }
    }

    private fun createHelpButton(): JButton {
        return JButton(AllIcons.Actions.Help).apply {
            toolTipText = "表达式帮助"
            isFocusable = false
            installButtonInteraction(this, ButtonKind.TOOL)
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
            isFocusable = false
            iconTextGap = 6
            installButtonInteraction(this, ButtonKind.PRIMARY)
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

    override fun pluginVersion(): String = "0.0.6"
}
