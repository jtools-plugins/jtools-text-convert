# JTools Text Convert

一个 IntelliJ IDEA 插件，用于批量文本处理和转换，支持 SpEL 表达式。

## 功能特性

- **批量文本处理**: 按分隔符拆分文本，对每行应用转换表达式，再用连接符合并
- **SpEL 表达式支持**: 使用 Spring Expression Language 进行灵活的文本转换
- **智能代码补全**: 输入时自动提示可用函数和方法 (Ctrl+Space)
- **文件导入**: 支持导入 txt、csv、xlsx 文件
- **一键复制**: 快速复制处理结果到剪贴板

## 内置函数

### 加密哈希
| 函数 | 说明 |
|------|------|
| `md5(#value)` | MD5 加密 |
| `sha1(#value)` | SHA1 加密 |
| `sha256(#value)` | SHA256 加密 |
| `sha512(#value)` | SHA512 加密 |

### 编码解码
| 函数 | 说明 |
|------|------|
| `base64(#value)` | Base64 编码 |
| `base64Decode(#value)` | Base64 解码 |
| `hex(#value)` | 十六进制编码 |
| `unhex(#value)` | 十六进制解码 |
| `urlEncode(#value)` | URL 编码 |
| `urlDecode(#value)` | URL 解码 |
| `escape(#value)` | Java 转义 |
| `unescape(#value)` | Java 反转义 |
| `escapeHtml(#value)` | HTML 转义 |
| `unescapeHtml(#value)` | HTML 反转义 |
| `escapeXml(#value)` | XML 转义 |
| `unescapeXml(#value)` | XML 反转义 |

### 字符串包装
| 函数 | 说明 |
|------|------|
| `fillSingleQuote(#value)` | 添加单引号 `'value'` |
| `fillDoubleQuote(#value)` | 添加双引号 `"value"` |
| `fillQuote(#value, "q")` | 添加指定引号 |
| `prefix(#value, "pre")` | 添加前缀 |
| `suffix(#value, "suf")` | 添加后缀 |
| `wrap(#value, "[", "]")` | 左右包围 |


### 生成函数
| 函数 | 说明 |
|------|------|
| `uuid()` | 生成 UUID |
| `uuidShort()` | 生成无横线 UUID |
| `timestamp()` | 当前时间戳 |
| `now("yyyy-MM-dd HH:mm:ss")` | 当前时间格式化 |
| `random()` | 随机数 (0-1) |
| `randomInt(100)` | 随机整数 (0-max) |
| `randomRange(1, 100)` | 随机整数 (min-max) |
| `formatDate(#value, "yyyy-MM-dd")` | 格式化日期 |

### 字符串处理
| 函数 | 说明 |
|------|------|
| `repeat(#value, 3)` | 重复字符串 |
| `reverse(#value)` | 反转字符串 |
| `capitalize(#value)` | 首字母大写 |
| `camelCase(#value)` | 转驼峰命名 |
| `snakeCase(#value)` | 转下划线命名 |
| `kebabCase(#value)` | 转短横线命名 |
| `padLeft(#value, 10, '0')` | 左填充 |
| `padRight(#value, 10, ' ')` | 右填充 |
| `truncate(#value, 10)` | 截断字符串 |
| `ifEmpty(#value, "默认值")` | 空值替换 |
| `ifBlank(#value, "默认值")` | 空白替换 |
| `len(#value)` | 获取长度 |

## 内置变量

| 变量 | 说明 |
|------|------|
| `#value` | 当前处理的值 |
| `#index` | 当前行号 (从 0 开始) |

## 使用示例

### SQL IN 语句
```
输入:
apple
banana
orange

表达式: fillSingleQuote(#value)
连接符: ,

输出: 'apple','banana','orange'
```

### 批量 MD5 加密
```
表达式: md5(#value)
```

### 添加序号前缀
```
表达式: (#index + 1) + '. ' + #value
```

### 条件处理
```
表达式: #value.length() > 5 ? #value : '[短]' + #value
```

### 驼峰转下划线
```
表达式: snakeCase(#value)
```

## 快捷键

- `Ctrl+Space`: 显示代码补全提示
- `↑/↓`: 在补全列表中导航
- `Enter`: 应用选中的补全项
- `Esc`: 关闭补全列表

## 更新日志

### 0.0.6
- 界面布局美化，按钮交互效果优化
- 新增智能体 function calling 支持，并完善使用提示
- 新增 Unicode 编码/解码函数

## 构建

```bash
./gradlew shadowJar
```

构建产物位于 `build/libs/` 目录。

## 依赖

- IntelliJ Platform SDK 2022.3+
- Spring Expression Language
- Apache Commons Codec
- Hutool POI

## License

MIT License
