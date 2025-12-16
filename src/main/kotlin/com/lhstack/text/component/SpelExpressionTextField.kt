package com.lhstack.text.component

import com.intellij.icons.AllIcons
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.project.Project
import com.intellij.ui.components.JBTextField
import com.intellij.util.ui.JBUI
import java.awt.event.KeyAdapter
import java.awt.event.KeyEvent
import javax.swing.*
import javax.swing.text.BadLocationException

class SpelExpressionTextField(
    private val project: Project,
    initialValue: String = "",
    private val completionProvider: SpelCompletionProvider = SpelCompletionProvider()
) : JBTextField(initialValue), Disposable {

    private var completionPopup: JPopupMenu? = null
    private var selectedCompletionIndex = 0
    private var currentCompletions: List<SpelCompletionItem> = emptyList()
    
    init {
        emptyText.text = "SpEL表达式 (Ctrl+Space提示)"
        setupAutoCompletion()
        setupSyntaxHighlighting()
    }

    override fun dispose() {
        completionPopup?.isVisible = false
        completionPopup = null
    }

    private fun setupAutoCompletion() {
        addKeyListener(object : KeyAdapter() {
            override fun keyPressed(e: KeyEvent) {
                when {
                    e.keyCode == KeyEvent.VK_SPACE && e.isControlDown -> {
                        showCompletionPopup()
                        e.consume()
                    }
                    e.keyCode == KeyEvent.VK_ESCAPE -> {
                        hideCompletionPopup()
                        e.consume()
                    }
                    e.keyCode == KeyEvent.VK_UP && completionPopup?.isVisible == true -> {
                        navigateCompletion(-1)
                        e.consume()
                    }
                    e.keyCode == KeyEvent.VK_DOWN && completionPopup?.isVisible == true -> {
                        navigateCompletion(1)
                        e.consume()
                    }
                    e.keyCode == KeyEvent.VK_ENTER && completionPopup?.isVisible == true -> {
                        applySelectedCompletion()
                        e.consume()
                    }
                }
            }
            
            override fun keyTyped(e: KeyEvent) {
                SwingUtilities.invokeLater {
                    when (e.keyChar) {
                        '#', '.' -> showCompletionPopup()
                        '(' -> showFunctionParameterHint()
                        else -> {
                            // 检查是否输入了函数名或其他触发条件
                            if (e.keyChar.isLetterOrDigit() || e.keyChar == '_') {
                                checkAndTriggerCompletion()
                            }
                        }
                    }
                }
            }
            
            override fun keyReleased(e: KeyEvent) {
                if (e.keyCode == KeyEvent.VK_BACK_SPACE) {
                    SwingUtilities.invokeLater {
                        updateCompletionIfVisible()
                    }
                }
            }
        })
    }

    private fun setupSyntaxHighlighting() {
        // 添加简单的语法高亮提示
        toolTipText = "SpEL表达式输入框 - 按Ctrl+Space显示提示"
    }

    private fun showCompletionPopup() {
        hideCompletionPopup()
        
        val caretPosition = caretPosition
        val text = this.text
        val completions = completionProvider.getCompletions(text, caretPosition)
        
        if (completions.isNotEmpty()) {
            completionPopup = createCompletionPopup(completions, caretPosition)
            showPopup(completionPopup!!)
        }
    }

    private fun createCompletionPopup(completions: List<SpelCompletionItem>, caretPosition: Int): JPopupMenu {
        val popup = JPopupMenu().apply {
            isFocusable = false
            border = JBUI.Borders.customLine(JBUI.CurrentTheme.CustomFrameDecorations.separatorForeground(), 1)
        }
        
        val maxItems = 12
        val itemsToShow = completions.take(maxItems)
        currentCompletions = itemsToShow
        selectedCompletionIndex = 0
        
        itemsToShow.forEachIndexed { index, completion ->
            val icon = getCompletionIcon(completion.type)
            val menuItem = JMenuItem().apply {
                this.icon = icon
                text = "<html><b>${completion.displayText}</b> <span style='color:#808080;font-size:90%'>${completion.description}</span></html>"
                border = JBUI.Borders.empty(4, 8)
                background = if (index == 0) JBUI.CurrentTheme.List.Selection.background(true) else UIManager.getColor("Menu.background")
                foreground = if (index == 0) JBUI.CurrentTheme.List.Selection.foreground(true) else UIManager.getColor("Menu.foreground")
                addActionListener {
                    insertCompletion(completion, caretPosition)
                    hideCompletionPopup()
                }
            }
            popup.add(menuItem)
        }
        
        if (completions.size > maxItems) {
            popup.addSeparator()
            val moreItem = JMenuItem("... 还有 ${completions.size - maxItems} 个选项").apply {
                isEnabled = false
                border = JBUI.Borders.empty(2, 8)
            }
            popup.add(moreItem)
        }
        
        return popup
    }
    
    private fun getCompletionIcon(type: SpelCompletionType): Icon {
        return when (type) {
            SpelCompletionType.VARIABLE -> AllIcons.Nodes.Variable
            SpelCompletionType.FUNCTION -> AllIcons.Nodes.Function
            SpelCompletionType.METHOD -> AllIcons.Nodes.Method
            SpelCompletionType.OPERATOR -> AllIcons.Nodes.Static
            SpelCompletionType.EXPRESSION -> AllIcons.Nodes.Lambda
            SpelCompletionType.EXAMPLE -> AllIcons.Actions.Lightning
        }
    }

    private fun showPopup(popup: JPopupMenu) {
        try {
            val caretRect = modelToView(caretPosition)
            if (caretRect != null) {
                popup.show(this, caretRect.x, caretRect.y + caretRect.height)
            }
        } catch (e: BadLocationException) {
            // 如果获取光标位置失败，显示在组件下方
            popup.show(this, 0, height)
        }
    }

    private fun hideCompletionPopup() {
        completionPopup?.isVisible = false
        completionPopup = null
        currentCompletions = emptyList()
        selectedCompletionIndex = 0
    }
    
    private fun navigateCompletion(direction: Int) {
        if (currentCompletions.isEmpty() || completionPopup?.isVisible != true) return
        
        val oldIndex = selectedCompletionIndex
        selectedCompletionIndex = (selectedCompletionIndex + direction).coerceIn(0, currentCompletions.size - 1)
        
        if (oldIndex != selectedCompletionIndex) {
            updateCompletionSelection()
        }
    }
    
    private fun updateCompletionSelection() {
        completionPopup?.let { popup ->
            for (i in 0 until popup.componentCount) {
                val component = popup.getComponent(i)
                if (component is JMenuItem && i < currentCompletions.size) {
                    if (i == selectedCompletionIndex) {
                        component.background = JBUI.CurrentTheme.List.Selection.background(true)
                        component.foreground = JBUI.CurrentTheme.List.Selection.foreground(true)
                    } else {
                        component.background = UIManager.getColor("Menu.background")
                        component.foreground = UIManager.getColor("Menu.foreground")
                    }
                }
            }
            popup.repaint()
        }
    }
    
    private fun applySelectedCompletion() {
        if (selectedCompletionIndex < currentCompletions.size) {
            val completion = currentCompletions[selectedCompletionIndex]
            insertCompletion(completion, caretPosition)
            hideCompletionPopup()
        }
    }
    
    private fun checkAndTriggerCompletion() {
        val text = this.text
        val caretPos = caretPosition
        
        if (text.isNotEmpty() && caretPos > 0) {
            val currentWord = getCurrentWordBeforeCaret(text, caretPos)
            // 如果输入了函数名的一部分，显示相关提示
            if (currentWord.length >= 2 && shouldTriggerCompletion(currentWord)) {
                showCompletionPopup()
            }
        }
    }
    
    private fun shouldTriggerCompletion(word: String): Boolean {
        val lowerWord = word.lowercase()
        return completionProvider.getFunctionNames().any { 
            it.lowercase().startsWith(lowerWord) 
        } || completionProvider.getMethodNames().any {
            it.lowercase().startsWith(lowerWord)
        }
    }
    
    private fun getCurrentWordBeforeCaret(text: String, caretPos: Int): String {
        var start = caretPos - 1
        while (start >= 0 && (text[start].isLetterOrDigit() || text[start] == '_')) {
            start--
        }
        return text.substring(start + 1, caretPos)
    }

    private fun updateCompletionIfVisible() {
        if (completionPopup?.isVisible == true) {
            showCompletionPopup()
        }
    }

    private fun insertCompletion(completion: SpelCompletionItem, originalCaretPosition: Int) {
        ApplicationManager.getApplication().runWriteAction {
            try {
                val currentText = this.text
                val wordStart = findWordStart(currentText, originalCaretPosition)
                val wordEnd = findWordEnd(currentText, originalCaretPosition)
                
                // 替换当前单词
                val newText = currentText.substring(0, wordStart) + 
                             completion.insertText + 
                             currentText.substring(wordEnd)
                
                this.text = newText
                
                // 设置新的光标位置
                val newCaretPos = wordStart + completion.insertText.length + completion.caretOffset
                caretPosition = newCaretPos.coerceIn(0, this.text.length)
                
            } catch (e: Exception) {
                // 如果插入失败，至少关闭弹窗
                hideCompletionPopup()
            }
        }
    }

    private fun showFunctionParameterHint() {
        val text = this.text
        val caretPos = caretPosition
        
        // 查找当前光标前的函数名
        val functionName = findFunctionNameBeforeCaret(text, caretPos)
        if (functionName.isNotEmpty()) {
            val hint = completionProvider.getFunctionParameterHint(functionName)
            if (hint.isNotEmpty()) {
                showParameterHint(hint)
            }
        }
    }

    private fun showParameterHint(hint: String) {
        // 显示参数提示
        val tooltip = JToolTip()
        tooltip.tipText = hint
        
        SwingUtilities.invokeLater {
            try {
                val caretRect = modelToView(caretPosition)
                if (caretRect != null) {
                    val popup = PopupFactory.getSharedInstance().getPopup(
                        this, tooltip, 
                        caretRect.x + locationOnScreen.x, 
                        caretRect.y + locationOnScreen.y - 25
                    )
                    popup.show()
                    
                    // 3秒后自动隐藏
                    Timer(3000) { popup.hide() }.apply {
                        isRepeats = false
                        start()
                    }
                }
            } catch (e: Exception) {
                // 忽略错误
            }
        }
    }

    private fun findWordStart(text: String, offset: Int): Int {
        var start = offset - 1
        while (start >= 0 && (text[start].isLetterOrDigit() || text[start] in "_#.")) {
            start--
        }
        return start + 1
    }

    private fun findWordEnd(text: String, offset: Int): Int {
        var end = offset
        while (end < text.length && (text[end].isLetterOrDigit() || text[end] in "_#.")) {
            end++
        }
        return end
    }

    private fun findFunctionNameBeforeCaret(text: String, caretPos: Int): String {
        var pos = caretPos - 2 // 跳过 '('
        while (pos >= 0 && text[pos].isWhitespace()) pos--
        
        val end = pos + 1
        while (pos >= 0 && (text[pos].isLetterOrDigit() || text[pos] == '_')) {
            pos--
        }
        
        return if (pos + 1 < end) text.substring(pos + 1, end) else ""
    }
}

data class SpelCompletionItem(
    val displayText: String,
    val insertText: String,
    val description: String,
    val caretOffset: Int = 0,
    val type: SpelCompletionType = SpelCompletionType.EXPRESSION
)

enum class SpelCompletionType {
    VARIABLE,        // 变量如 #value
    FUNCTION,        // 自定义函数如 md5()
    METHOD,          // 字符串方法如 .length()
    OPERATOR,        // 操作符如 +, ?:
    EXPRESSION,      // 完整表达式
    EXAMPLE         // 示例
}

class SpelCompletionProvider {
    
    private val variables = listOf(
        SpelCompletionItem("#value", "#value", "当前处理的值变量", 0, SpelCompletionType.VARIABLE),
        SpelCompletionItem("#index", "#index", "当前行号(从0开始)", 0, SpelCompletionType.VARIABLE),
        SpelCompletionItem("#root", "#root", "根对象引用", 0, SpelCompletionType.VARIABLE),
        SpelCompletionItem("#this", "#this", "当前对象引用", 0, SpelCompletionType.VARIABLE)
    )
    
    private val customFunctions = listOf(
        // 加密哈希函数
        SpelCompletionItem("md5(#value)", "md5(#value)", "MD5加密，返回32位小写十六进制", 0, SpelCompletionType.FUNCTION),
        SpelCompletionItem("sha1(#value)", "sha1(#value)", "SHA1加密", 0, SpelCompletionType.FUNCTION),
        SpelCompletionItem("sha256(#value)", "sha256(#value)", "SHA256加密", 0, SpelCompletionType.FUNCTION),
        SpelCompletionItem("sha512(#value)", "sha512(#value)", "SHA512加密", 0, SpelCompletionType.FUNCTION),
        
        // 编码解码函数
        SpelCompletionItem("base64(#value)", "base64(#value)", "Base64编码", 0, SpelCompletionType.FUNCTION),
        SpelCompletionItem("base64Decode(#value)", "base64Decode(#value)", "Base64解码", 0, SpelCompletionType.FUNCTION),
        SpelCompletionItem("urlEncode(#value)", "urlEncode(#value)", "URL编码", 0, SpelCompletionType.FUNCTION),
        SpelCompletionItem("urlDecode(#value)", "urlDecode(#value)", "URL解码", 0, SpelCompletionType.FUNCTION),
        SpelCompletionItem("hex(#value)", "hex(#value)", "十六进制编码", 0, SpelCompletionType.FUNCTION),
        SpelCompletionItem("unhex(#value)", "unhex(#value)", "十六进制解码", 0, SpelCompletionType.FUNCTION),
        SpelCompletionItem("escape(#value)", "escape(#value)", "Java转义", 0, SpelCompletionType.FUNCTION),
        SpelCompletionItem("unescape(#value)", "unescape(#value)", "Java反转义", 0, SpelCompletionType.FUNCTION),
        SpelCompletionItem("escapeHtml(#value)", "escapeHtml(#value)", "HTML转义", 0, SpelCompletionType.FUNCTION),
        SpelCompletionItem("unescapeHtml(#value)", "unescapeHtml(#value)", "HTML反转义", 0, SpelCompletionType.FUNCTION),
        SpelCompletionItem("escapeXml(#value)", "escapeXml(#value)", "XML转义", 0, SpelCompletionType.FUNCTION),
        SpelCompletionItem("unescapeXml(#value)", "unescapeXml(#value)", "XML反转义", 0, SpelCompletionType.FUNCTION),
        
        // 引号包围函数
        SpelCompletionItem("fillSingleQuote(#value)", "fillSingleQuote(#value)", "添加单引号: 'value'", 0, SpelCompletionType.FUNCTION),
        SpelCompletionItem("fillDoubleQuote(#value)", "fillDoubleQuote(#value)", "添加双引号: \"value\"", 0, SpelCompletionType.FUNCTION),
        SpelCompletionItem("fillQuote(#value, \"q\")", "fillQuote(#value, \"\")", "添加指定引号", -2, SpelCompletionType.FUNCTION),
        SpelCompletionItem("prefix(#value, \"pre\")", "prefix(#value, \"\")", "添加前缀", -2, SpelCompletionType.FUNCTION),
        SpelCompletionItem("suffix(#value, \"suf\")", "suffix(#value, \"\")", "添加后缀", -2, SpelCompletionType.FUNCTION),
        SpelCompletionItem("wrap(#value, \"[\", \"]\")", "wrap(#value, \"\", \"\")", "左右包围", -5, SpelCompletionType.FUNCTION),
        
        // 生成函数
        SpelCompletionItem("uuid()", "uuid()", "生成UUID", 0, SpelCompletionType.FUNCTION),
        SpelCompletionItem("uuidShort()", "uuidShort()", "生成无横线UUID", 0, SpelCompletionType.FUNCTION),
        SpelCompletionItem("timestamp()", "timestamp()", "当前时间戳", 0, SpelCompletionType.FUNCTION),
        SpelCompletionItem("now(\"pattern\")", "now(\"yyyy-MM-dd HH:mm:ss\")", "当前时间格式化", -2, SpelCompletionType.FUNCTION),
        SpelCompletionItem("random()", "random()", "随机数(0-1)", 0, SpelCompletionType.FUNCTION),
        SpelCompletionItem("randomInt(max)", "randomInt(100)", "随机整数(0-max)", -4, SpelCompletionType.FUNCTION),
        SpelCompletionItem("randomRange(min, max)", "randomRange(1, 100)", "随机整数(min-max)", -6, SpelCompletionType.FUNCTION),
        
        // 日期函数
        SpelCompletionItem("formatDate(#value, \"pattern\")", "formatDate(#value, \"yyyy-MM-dd\")", "格式化日期", -2, SpelCompletionType.FUNCTION),
        
        // 字符串处理函数
        SpelCompletionItem("repeat(#value, n)", "repeat(#value, 2)", "重复字符串n次", -2, SpelCompletionType.FUNCTION),
        SpelCompletionItem("reverse(#value)", "reverse(#value)", "反转字符串", 0, SpelCompletionType.FUNCTION),
        SpelCompletionItem("capitalize(#value)", "capitalize(#value)", "首字母大写", 0, SpelCompletionType.FUNCTION),
        SpelCompletionItem("camelCase(#value)", "camelCase(#value)", "转驼峰命名", 0, SpelCompletionType.FUNCTION),
        SpelCompletionItem("snakeCase(#value)", "snakeCase(#value)", "转下划线命名", 0, SpelCompletionType.FUNCTION),
        SpelCompletionItem("kebabCase(#value)", "kebabCase(#value)", "转短横线命名", 0, SpelCompletionType.FUNCTION),
        SpelCompletionItem("padLeft(#value, len, char)", "padLeft(#value, 10, '0')", "左填充", -6, SpelCompletionType.FUNCTION),
        SpelCompletionItem("padRight(#value, len, char)", "padRight(#value, 10, ' ')", "右填充", -6, SpelCompletionType.FUNCTION),
        SpelCompletionItem("truncate(#value, maxLen)", "truncate(#value, 10)", "截断字符串", -2, SpelCompletionType.FUNCTION),
        SpelCompletionItem("ifEmpty(#value, default)", "ifEmpty(#value, \"默认值\")", "空值替换", -2, SpelCompletionType.FUNCTION),
        SpelCompletionItem("ifBlank(#value, default)", "ifBlank(#value, \"默认值\")", "空白替换", -2, SpelCompletionType.FUNCTION),
        SpelCompletionItem("len(#value)", "len(#value)", "获取长度", 0, SpelCompletionType.FUNCTION)
    )
    
    private val stringMethods = listOf(
        SpelCompletionItem(".length()", ".length()", "获取字符串长度", 0, SpelCompletionType.METHOD),
        SpelCompletionItem(".toUpperCase()", ".toUpperCase()", "转大写", 0, SpelCompletionType.METHOD),
        SpelCompletionItem(".toLowerCase()", ".toLowerCase()", "转小写", 0, SpelCompletionType.METHOD),
        SpelCompletionItem(".trim()", ".trim()", "去除首尾空格", 0, SpelCompletionType.METHOD),
        SpelCompletionItem(".substring(start, end)", ".substring(0, )", "截取子字符串", -1, SpelCompletionType.METHOD),
        SpelCompletionItem(".replace(old, new)", ".replace('', '')", "替换内容", -6, SpelCompletionType.METHOD),
        SpelCompletionItem(".replaceAll(regex, new)", ".replaceAll('', '')", "正则替换", -6, SpelCompletionType.METHOD),
        SpelCompletionItem(".startsWith(prefix)", ".startsWith('')", "是否以指定前缀开始", -2, SpelCompletionType.METHOD),
        SpelCompletionItem(".endsWith(suffix)", ".endsWith('')", "是否以指定后缀结束", -2, SpelCompletionType.METHOD),
        SpelCompletionItem(".contains(text)", ".contains('')", "是否包含指定文本", -2, SpelCompletionType.METHOD),
        SpelCompletionItem(".matches(regex)", ".matches('')", "正则匹配", -2, SpelCompletionType.METHOD),
        SpelCompletionItem(".split(delimiter)", ".split('')", "分割字符串", -2, SpelCompletionType.METHOD),
        SpelCompletionItem(".charAt(index)", ".charAt(0)", "获取指定位置字符", -2, SpelCompletionType.METHOD),
        SpelCompletionItem(".indexOf(str)", ".indexOf('')", "查找子串位置", -2, SpelCompletionType.METHOD),
        SpelCompletionItem(".isEmpty()", ".isEmpty()", "是否为空", 0, SpelCompletionType.METHOD),
        SpelCompletionItem(".isBlank()", ".isBlank()", "是否为空白", 0, SpelCompletionType.METHOD)
    )
    
    private val operators = listOf(
        SpelCompletionItem("+ \"text\"", " + \"\"", "字符串连接", -1, SpelCompletionType.OPERATOR),
        SpelCompletionItem("condition ? \"true\" : \"false\"", " ? \"\" : \"\"", "三元运算符", -7, SpelCompletionType.OPERATOR),
        SpelCompletionItem("?.method", "?.", "安全导航操作符", 0, SpelCompletionType.OPERATOR),
        SpelCompletionItem("?:", " ?: \"\"", "Elvis操作符(空值替换)", -1, SpelCompletionType.OPERATOR),
        SpelCompletionItem("== \"value\"", " == \"\"", "相等比较", -1, SpelCompletionType.OPERATOR),
        SpelCompletionItem("!= \"value\"", " != \"\"", "不等比较", -1, SpelCompletionType.OPERATOR),
        SpelCompletionItem("&& condition", " && ", "逻辑与", 0, SpelCompletionType.OPERATOR),
        SpelCompletionItem("|| condition", " || ", "逻辑或", 0, SpelCompletionType.OPERATOR)
    )
    
    private val examples = listOf(
        SpelCompletionItem("示例: 添加前缀", "\"prefix_\" + #value", "为值添加前缀", 0, SpelCompletionType.EXAMPLE),
        SpelCompletionItem("示例: SQL单引号", "fillSingleQuote(#value)", "SQL值包装", 0, SpelCompletionType.EXAMPLE),
        SpelCompletionItem("示例: 条件处理", "#value.length() > 5 ? #value : \"short\"", "根据长度条件处理", 0, SpelCompletionType.EXAMPLE),
        SpelCompletionItem("示例: 格式化包围", "\"【\" + #value.trim() + \"】\"", "特殊符号包围", 0, SpelCompletionType.EXAMPLE),
        SpelCompletionItem("示例: 大写转换", "#value.trim().toUpperCase()", "去空格转大写", 0, SpelCompletionType.EXAMPLE),
        SpelCompletionItem("示例: MD5加密", "md5(#value)", "MD5加密", 0, SpelCompletionType.EXAMPLE),
        SpelCompletionItem("示例: Base64编码", "base64(#value)", "Base64编码", 0, SpelCompletionType.EXAMPLE),
        SpelCompletionItem("示例: 驼峰转换", "camelCase(#value)", "转驼峰命名", 0, SpelCompletionType.EXAMPLE),
        SpelCompletionItem("示例: 日期格式化", "formatDate(#value, 'yyyy-MM-dd')", "格式化日期", 0, SpelCompletionType.EXAMPLE),
        SpelCompletionItem("示例: 数据拼接", "#value + '|' + uuid()", "拼接数据", 0, SpelCompletionType.EXAMPLE),
        SpelCompletionItem("示例: 空值处理", "ifEmpty(#value, '默认值')", "空值替换", 0, SpelCompletionType.EXAMPLE),
        SpelCompletionItem("示例: 当前时间", "now('yyyy-MM-dd HH:mm:ss')", "获取当前时间", 0, SpelCompletionType.EXAMPLE)
    )

    fun getCompletions(text: String, caretOffset: Int): List<SpelCompletionItem> {
        val completions = mutableListOf<SpelCompletionItem>()
        val currentWord = getCurrentWord(text, caretOffset)
        val contextBeforeCaret = if (caretOffset > 0) text.substring(0, caretOffset) else ""
        
        when {
            // 空输入或刚开始输入 - 显示最常用的
            currentWord.isEmpty() || text.trim().isEmpty() -> {
                completions.addAll(variables)
                completions.addAll(customFunctions.take(5))
                completions.addAll(examples.take(3))
            }
            
            // 输入 # 开头 - 显示变量
            currentWord.startsWith("#") -> {
                completions.addAll(variables.filter { 
                    it.displayText.startsWith(currentWord, ignoreCase = true) 
                })
                // 如果没有匹配的变量，显示包含#value的函数
                if (completions.isEmpty()) {
                    completions.addAll(customFunctions.filter { 
                        it.displayText.contains("#value")
                    })
                }
            }
            
            // 输入 . 或者上下文包含 . - 显示方法
            currentWord.startsWith(".") || contextBeforeCaret.contains('.') -> {
                completions.addAll(stringMethods.filter {
                    it.displayText.startsWith(currentWord, ignoreCase = true)
                })
            }
            
            // 输入函数名的一部分 - 智能匹配
            else -> {
                val lowerWord = currentWord.lowercase()
                
                // 优先显示函数名开头匹配的
                val startWithMatches = customFunctions.filter { 
                    it.displayText.lowercase().startsWith(lowerWord)
                }
                completions.addAll(startWithMatches)
                
                // 再显示包含该单词的函数
                val containsMatches = customFunctions.filter { 
                    !startWithMatches.contains(it) && it.displayText.lowercase().contains(lowerWord)
                }
                completions.addAll(containsMatches)
                
                // 显示匹配的方法
                val methodMatches = stringMethods.filter { 
                    it.displayText.lowercase().contains(lowerWord)
                }
                completions.addAll(methodMatches)
                
                // 如果没有匹配的函数或方法，显示变量和操作符
                if (completions.isEmpty()) {
                    completions.addAll(variables)
                    completions.addAll(operators.take(3))
                }
                
                // 如果还是没有，显示示例
                if (completions.size < 3) {
                    completions.addAll(examples.take(3 - completions.size))
                }
            }
        }
        
        return completions.distinctBy { it.displayText }.take(12)
    }

    fun getFunctionParameterHint(functionName: String): String {
        return when (functionName.lowercase()) {
            // 加密哈希
            "md5" -> "md5(value: String) -> String - MD5加密"
            "sha1" -> "sha1(value: String) -> String - SHA1加密"
            "sha256" -> "sha256(value: String) -> String - SHA256加密"
            "sha512" -> "sha512(value: String) -> String - SHA512加密"
            // 编码解码
            "base64" -> "base64(value: String) -> String - Base64编码"
            "base64decode" -> "base64Decode(value: String) -> String - Base64解码"
            "urlencode" -> "urlEncode(value: String) -> String - URL编码"
            "urldecode" -> "urlDecode(value: String) -> String - URL解码"
            "hex" -> "hex(value: String) -> String - 十六进制编码"
            "unhex" -> "unhex(value: String) -> String - 十六进制解码"
            "escape" -> "escape(value: String) -> String - Java转义"
            "unescape" -> "unescape(value: String) -> String - Java反转义"
            "escapehtml" -> "escapeHtml(value: String) -> String - HTML转义"
            "unescapehtml" -> "unescapeHtml(value: String) -> String - HTML反转义"
            "escapexml" -> "escapeXml(value: String) -> String - XML转义"
            "unescapexml" -> "unescapeXml(value: String) -> String - XML反转义"
            // 引号包围
            "fillsinglequote" -> "fillSingleQuote(value: String) -> String - 添加单引号"
            "filldoublequote" -> "fillDoubleQuote(value: String) -> String - 添加双引号"
            "fillquote" -> "fillQuote(value: String, quote: String) -> String - 添加指定引号"
            "prefix" -> "prefix(value: String, pre: String) -> String - 添加前缀"
            "suffix" -> "suffix(value: String, suf: String) -> String - 添加后缀"
            "wrap" -> "wrap(value: String, left: String, right: String) -> String - 左右包围"
            // 生成函数
            "uuid" -> "uuid() -> String - 生成UUID"
            "uuidshort" -> "uuidShort() -> String - 生成无横线UUID"
            "timestamp" -> "timestamp() -> Long - 获取时间戳"
            "now" -> "now(pattern?: String) -> String - 当前时间格式化"
            "random" -> "random() -> Double - 随机数(0-1)"
            "randomint" -> "randomInt(max: Int) -> Int - 随机整数(0-max)"
            "randomrange" -> "randomRange(min: Int, max: Int) -> Int - 随机整数(min-max)"
            // 日期函数
            "formatdate" -> "formatDate(value: Any, pattern: String) -> String - 格式化日期"
            // 字符串处理
            "repeat" -> "repeat(value: String, times: Int) -> String - 重复字符串"
            "reverse" -> "reverse(value: String) -> String - 反转字符串"
            "capitalize" -> "capitalize(value: String) -> String - 首字母大写"
            "camelcase" -> "camelCase(value: String) -> String - 转驼峰命名"
            "snakecase" -> "snakeCase(value: String) -> String - 转下划线命名"
            "kebabcase" -> "kebabCase(value: String) -> String - 转短横线命名"
            "padleft" -> "padLeft(value: String, length: Int, char?: Char) -> String - 左填充"
            "padright" -> "padRight(value: String, length: Int, char?: Char) -> String - 右填充"
            "truncate" -> "truncate(value: String, maxLength: Int, suffix?: String) -> String - 截断"
            "ifempty" -> "ifEmpty(value: String, default: String) -> String - 空值替换"
            "ifblank" -> "ifBlank(value: String, default: String) -> String - 空白替换"
            "len" -> "len(value: String) -> Int - 获取长度"
            "index" -> "index(value: String, index: Int) -> String - 获取指定位置字符"
            // 字符串方法
            "substring" -> "substring(startIndex: int, endIndex?: int) -> String - 截取子字符串"
            "replace" -> "replace(oldValue: String, newValue: String) -> String - 替换文本"
            "replaceall" -> "replaceAll(regex: String, replacement: String) -> String - 正则替换"
            "split" -> "split(delimiter: String) -> String[] - 分割字符串"
            "charat" -> "charAt(index: Int) -> Char - 获取指定位置字符"
            "indexof" -> "indexOf(str: String) -> Int - 查找子串位置"
            else -> ""
        }
    }
    
    fun getFunctionNames(): List<String> {
        return customFunctions.map { 
            it.displayText.substringBefore('(').trim()
        }
    }
    
    fun getMethodNames(): List<String> {
        return stringMethods.map { 
            it.displayText.substringBefore('(').removePrefix(".")
        }
    }
    
    private fun getCurrentWord(text: String, caretOffset: Int): String {
        val start = findWordStart(text, caretOffset)
        val end = findWordEnd(text, caretOffset)
        return if (start < end && start >= 0 && end <= text.length) {
            text.substring(start, end)
        } else ""
    }
    
    private fun findWordStart(text: String, offset: Int): Int {
        var start = offset - 1
        while (start >= 0 && (text[start].isLetterOrDigit() || text[start] in "_#.")) {
            start--
        }
        return start + 1
    }
    
    private fun findWordEnd(text: String, offset: Int): Int {
        var end = offset
        while (end < text.length && (text[end].isLetterOrDigit() || text[end] in "_#.")) {
            end++
        }
        return end
    }
}