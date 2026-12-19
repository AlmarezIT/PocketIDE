package com.pocketcode.app.editor

/**
 * Abbreviation shortcuts ported from `src/snip.mjs`.
 * `¦` marks the cursor, `\t` marks one indent unit, `\n` marks a newline
 * (subsequent lines are prefixed with the current line indentation).
 */
object Abbreviations {
    const val CURSOR_MARK = '\u00A6'

    data class Expanded(val text: String, val cursor: Int)

    /** Indent unit per legacy language kind (`U` in snip.mjs). */
    private val INDENT: Map<String, String> = mapOf(
        "py" to "    ", "java" to "    ", "kt" to "    ", "cs" to "    ",
        "rs" to "    ", "php" to "    ", "cpp" to "    ", "go" to "\t",
    )

    private class Table {
        val byKind = LinkedHashMap<String, LinkedHashMap<String, String>>()

        fun add(kinds: String, vararg templates: Pair<String, String>) {
            for (kind in kinds.split(' ')) {
                val map = byKind.getOrPut(kind) { LinkedHashMap() }
                for ((names, template) in templates) {
                    for (name in names.split(' ')) map[name] = template
                }
            }
        }
    }

    private val CM_IF = "if (\u00A6) {\n\t\n}"
    private val CM_IFELSE = "if (\u00A6) {\n\t\n} else {\n\t\n}"
    private val CM_WHILE = "while (\u00A6) {\n\t\n}"
    private val CM_DOWHILE = "do {\n\t\u00A6\n} while ();"
    private val CM_SWITCH = "switch (\u00A6) {\n\tcase x:\n\t\tbreak;\n\tdefault:\n\t\tbreak;\n}"

    private val table = Table().apply {
        add(
            "js java cs cpp php",
            "if" to CM_IF,
            "ifelse ife" to CM_IFELSE,
            "while wh" to CM_WHILE,
            "dowhile" to CM_DOWHILE,
            "switch sw" to CM_SWITCH,
        )
        add(
            "kt",
            "if" to CM_IF,
            "ifelse ife" to CM_IFELSE,
            "while wh" to CM_WHILE,
        )
        add(
            "java",
            "sout sysout" to "System.out.println(\u00A6);",
            "souf sysoutf" to "System.out.printf(\"\u00A6%n\");",
            "syserr serr" to "System.err.println(\u00A6);",
            "soutv" to "System.out.println(\"\u00A6 = \" + );",
            "psvm main" to "public static void main(String[] args) {\n\t\u00A6\n}",
            "fori" to "for (int i = 0; i < \u00A6; i++) {\n\t\n}",
            "forr" to "for (int i = \u00A6.length - 1; i >= 0; i--) {\n\t\n}",
            "iter foreach" to "for (var item : \u00A6) {\n\t\n}",
            "ifn" to "if (\u00A6 == null) {\n\t\n}",
            "inn" to "if (\u00A6 != null) {\n\t\n}",
            "tryf" to "try {\n\t\u00A6\n} catch (Exception e) {\n\te.printStackTrace();\n} finally {\n\t\n}",
            "class" to "public class \u00A6 {\n\t\n}",
            "iface" to "public interface \u00A6 {\n\t\n}",
            "enum" to "public enum \u00A6 {\n\t\n}",
            "sf" to "static final \u00A6",
            "psf" to "public static final \u00A6",
            "psfs" to "public static final String \u00A6 = \"\";",
            "thr" to "throw new \u00A6Exception(\"\");",
            "tostr" to "@Override\npublic String toString() {\n\treturn \"\u00A6\";\n}",
            "ctor" to "public \u00A6() {\n\t\n}",
            "list" to "List<\u00A6> list = new ArrayList<>();",
            "map" to "Map<\u00A6, > map = new HashMap<>();",
            "test" to "@Test\npublic void \u00A6() {\n\t\n}",
            "sc" to "Scanner sc = new Scanner(System.in);\u00A6",
            "sb" to "StringBuilder sb = new StringBuilder();\u00A6",
        )
        add(
            "kt",
            "main" to "fun main() {\n\t\u00A6\n}",
            "fun" to "fun \u00A6() {\n\t\n}",
            "pl sout" to "println(\u00A6)",
            "fori" to "for (i in 0 until \u00A6) {\n\t\n}",
            "iter" to "for (item in \u00A6) {\n\t\n}",
            "ifn" to "if (\u00A6 == null) {\n\t\n}",
            "inn" to "if (\u00A6 != null) {\n\t\n}",
            "when" to "when (\u00A6) {\n\t -> \n\telse -> \n}",
            "class" to "class \u00A6 {\n\t\n}",
            "data" to "data class \u00A6(val name: String)",
            "obj" to "object \u00A6 {\n\t\n}",
            "sealed" to "sealed class \u00A6",
            "lazy" to "val \u00A6 by lazy {\n\t\n}",
            "let" to "\u00A6?.let {\n\t\n}",
            "foreach" to "\u00A6.forEach {\n\t\n}",
            "tryf" to "try {\n\t\u00A6\n} catch (e: Exception) {\n\t\n} finally {\n\t\n}",
        )
        add(
            "js",
            "log clg" to "console.log(\u00A6);",
            "cerr" to "console.error(\u00A6);",
            "fn func" to "function \u00A6() {\n\t\n}",
            "afn arrow" to "const \u00A6 = () => {\n\t\n};",
            "asfn" to "async function \u00A6() {\n\t\n}",
            "fori" to "for (let i = 0; i < \u00A6.length; i++) {\n\t\n}",
            "forof" to "for (const item of \u00A6) {\n\t\n}",
            "forin" to "for (const key in \u00A6) {\n\t\n}",
            "foreach fe" to "\u00A6.forEach((item) => {\n\t\n});",
            "imp" to "import \u00A6 from \"\";",
            "exp" to "export default \u00A6;",
            "req" to "const \u00A6 = require(\"\");",
            "class" to "class \u00A6 {\n\tconstructor() {\n\t\t\n\t}\n}",
            "ctor" to "constructor(\u00A6) {\n\t\n}",
            "fetch" to "const res = await fetch(\u00A6);\nconst data = await res.json();",
            "timeout st" to "setTimeout(() => {\n\t\u00A6\n}, 1000);",
            "interval" to "setInterval(() => {\n\t\u00A6\n}, 1000);",
            "prom" to "new Promise((resolve, reject) => {\n\t\u00A6\n});",
            "qs" to "document.querySelector(\"\u00A6\")",
            "qsa" to "document.querySelectorAll(\"\u00A6\")",
            "gid" to "document.getElementById(\"\u00A6\")",
            "ael" to "\u00A6.addEventListener(\"click\", () => {\n\t\n});",
            "json" to "JSON.stringify(\u00A6)",
            "jp" to "JSON.parse(\u00A6)",
            "usestate" to "const [\u00A6, set] = useState();",
            "useeffect" to "useEffect(() => {\n\t\u00A6\n}, []);",
            "rfc" to "export default function \u00A6() {\n\treturn (\n\t\t<div></div>\n\t);\n}",
            "tryf" to "try {\n\t\u00A6\n} catch (err) {\n\tconsole.error(err);\n} finally {\n\t\n}",
        )
        add(
            "py",
            "main ifmain" to "if __name__ == \"__main__\":\n\t\u00A6",
            "def" to "def \u00A6():\n\tpass",
            "asy" to "async def \u00A6():\n\tpass",
            "class" to "class \u00A6:\n\tdef __init__(self):\n\t\tpass",
            "init" to "def __init__(self\u00A6):\n\tpass",
            "pr print" to "print(\u00A6)",
            "inp" to "input(\"\u00A6\")",
            "fori" to "for i in range(\u00A6):\n\tpass",
            "forenum" to "for i, item in enumerate(\u00A6):\n\tpass",
            "while" to "while \u00A6:\n\tpass",
            "ifelse ife" to "if \u00A6:\n\tpass\nelse:\n\tpass",
            "with" to "with open(\"\u00A6\") as f:\n\tpass",
            "lc" to "[\u00A6 for x in ]",
            "lam" to "lambda \u00A6: ",
            "imp" to "import \u00A6",
            "fromimp" to "from \u00A6 import ",
            "tryf" to "try:\n\t\u00A6\nexcept Exception as e:\n\tpass\nfinally:\n\tpass",
            "dataclass" to "@dataclass\nclass \u00A6:\n\tname: str",
            "prop" to "@property\ndef \u00A6(self):\n\treturn self._",
        )
        add(
            "cpp",
            "main" to "#include <iostream>\n\nint main() {\n\t\u00A6\n\treturn 0;\n}",
            "mainc" to "#include <stdio.h>\n\nint main() {\n\t\u00A6\n\treturn 0;\n}",
            "inc" to "#include <\u00A6>",
            "incl" to "#include \"\u00A6\"",
            "cout" to "std::cout << \u00A6 << std::endl;",
            "cin" to "std::cin >> \u00A6;",
            "printf pf" to "printf(\"\u00A6\\n\");",
            "scanf" to "scanf(\"%d\", &\u00A6);",
            "fori" to "for (int i = 0; i < \u00A6; i++) {\n\t\n}",
            "forr" to "for (int i = \u00A6 - 1; i >= 0; i--) {\n\t\n}",
            "range" to "for (auto& x : \u00A6) {\n\t\n}",
            "class" to "class \u00A6 {\npublic:\n\t\n};",
            "struct" to "struct \u00A6 {\n\t\n};",
            "vec" to "std::vector<\u00A6> v;",
            "ns" to "using namespace std;",
            "once" to "#pragma once",
            "guard" to "#ifndef HEADER_H\n#define HEADER_H\n\n\u00A6\n\n#endif",
            "tmpl" to "template <typename \u00A6T>",
            "lambda" to "[&](\u00A6) {\n\t\n}",
        )
        add(
            "cs",
            "cw" to "Console.WriteLine(\u00A6);",
            "cr" to "Console.ReadLine()",
            "svm main" to "static void Main(string[] args) {\n\t\u00A6\n}",
            "prop" to "public int \u00A6Name { get; set; }",
            "ctor" to "public \u00A6() {\n\t\n}",
            "fori" to "for (int i = 0; i < \u00A6; i++) {\n\t\n}",
            "foreach fore" to "foreach (var item in \u00A6) {\n\t\n}",
            "class" to "public class \u00A6 {\n\t\n}",
            "iface" to "public interface \u00A6 {\n\t\n}",
            "using" to "using \u00A6;",
            "ns" to "namespace \u00A6 {\n\t\n}",
            "lst" to "var list = new List<\u00A6>();",
            "dict" to "var dict = new Dictionary<\u00A6, >();",
            "tryf" to "try {\n\t\u00A6\n} catch (Exception ex) {\n\t\n} finally {\n\t\n}",
            "async" to "public async Task \u00A6Async() {\n\t\n}",
            "linq" to "\u00A6.Where(x => )",
            "lock" to "lock (\u00A6) {\n\t\n}",
        )
        add(
            "rs",
            "main" to "fn main() {\n\t\u00A6\n}",
            "fn" to "fn \u00A6() {\n\t\n}",
            "pl" to "println!(\"\u00A6\");",
            "pld" to "println!(\"{:?}\", \u00A6);",
            "if" to "if \u00A6 {\n\t\n}",
            "ifelse ife" to "if \u00A6 {\n\t\n} else {\n\t\n}",
            "while wh" to "while \u00A6 {\n\t\n}",
            "forin" to "for i in 0..\u00A6 {\n\t\n}",
            "match" to "match \u00A6 {\n\t_ => ,\n}",
            "ifl" to "if let Some(\u00A6) =  {\n\t\n}",
            "wl" to "while let Some(\u00A6) =  {\n\t\n}",
            "impl" to "impl \u00A6 {\n\t\n}",
            "struct" to "struct \u00A6 {\n\t\n}",
            "enum" to "enum \u00A6 {\n\t\n}",
            "trait" to "trait \u00A6 {\n\t\n}",
            "derive" to "#[derive(Debug, Clone)]",
            "test" to "#[test]\nfn \u00A6() {\n\t\n}",
            "mod" to "mod \u00A6 {\n\t\n}",
            "vec" to "let mut v: Vec<\u00A6> = Vec::new();",
            "res" to "fn \u00A6() -> Result<(), Box<dyn std::error::Error>> {\n\tOk(())\n}",
            "use" to "use \u00A6;",
        )
        add(
            "go",
            "main" to "package main\n\nimport \"fmt\"\n\nfunc main() {\n\t\u00A6\n}",
            "fn func" to "func \u00A6() {\n\t\n}",
            "pl fmtp" to "fmt.Println(\u00A6)",
            "pf" to "fmt.Printf(\"\u00A6\\n\")",
            "if" to "if \u00A6 {\n\t\n}",
            "for" to "for \u00A6 {\n\t\n}",
            "fori" to "for i := 0; i < \u00A6; i++ {\n\t\n}",
            "forr" to "for _, v := range \u00A6 {\n\t\n}",
            "iferr" to "if err != nil {\n\treturn \u00A6err\n}",
            "struct" to "type \u00A6 struct {\n\t\n}",
            "iface" to "type \u00A6 interface {\n\t\n}",
            "go" to "go func() {\n\t\u00A6\n}()",
            "defer" to "defer \u00A6",
            "sw switch" to "switch \u00A6 {\ncase x:\n\t\ndefault:\n}",
            "sel" to "select {\ncase <-\u00A6:\n}",
            "test" to "func Test\u00A6(t *testing.T) {\n\t\n}",
            "http" to "http.HandleFunc(\"/\u00A6\", func(w http.ResponseWriter, r *http.Request) {\n\t\n})",
            "mk" to "make([]\u00A6, 0)",
        )
        add(
            "php",
            "php" to "<?php\n\n\u00A6\n",
            "ec" to "echo \"\u00A6\";",
            "vd" to "var_dump(\u00A6);",
            "pre" to "echo \"<pre>\";\nprint_r(\u00A6);\necho \"</pre>\";",
            "fn func" to "function \u00A6() {\n\t\n}",
            "foreach fe" to "foreach (\$\u00A6 as \$item) {\n\t\n}",
            "fori" to "for (\$i = 0; \$i < \u00A6; \$i++) {\n\t\n}",
            "class" to "class \u00A6 {\n\t\n}",
            "ctor construct" to "public function __construct(\u00A6) {\n\t\n}",
            "pubf" to "public function \u00A6() {\n\t\n}",
            "prif" to "private function \u00A6() {\n\t\n}",
            "tryf" to "try {\n\t\u00A6\n} catch (Exception \$e) {\n\t\n} finally {\n\t\n}",
            "arr" to "$\u00A6 = [];",
            "ns" to "namespace \u00A6;",
            "use" to "use \u00A6;",
            "req" to "require_once \"\u00A6\";",
            "isset" to "isset($\u00A6)",
        )
        add(
            "sql",
            "sel" to "SELECT * FROM \u00A6;",
            "selw" to "SELECT * FROM \u00A6\nWHERE ;",
            "selc" to "SELECT COUNT(*) FROM \u00A6;",
            "ins" to "INSERT INTO \u00A6 ()\nVALUES ();",
            "upd" to "UPDATE \u00A6\nSET  = \nWHERE ;",
            "del" to "DELETE FROM \u00A6\nWHERE ;",
            "crt" to "CREATE TABLE \u00A6 (\n\tid INT PRIMARY KEY,\n\t\n);",
            "join" to "INNER JOIN \u00A6 ON ",
            "ljoin" to "LEFT JOIN \u00A6 ON ",
            "grp" to "GROUP BY \u00A6",
            "ord" to "ORDER BY \u00A6",
            "lim" to "LIMIT \u00A6;",
            "idx" to "CREATE INDEX idx_\u00A6 ON  ();",
            "alt" to "ALTER TABLE \u00A6\nADD COLUMN ;",
            "drop" to "DROP TABLE IF EXISTS \u00A6;",
            "case" to "CASE\n\tWHEN \u00A6 THEN \n\tELSE \nEND",
            "cte" to "WITH \u00A6 AS (\n\t\n)\nSELECT * FROM ;",
            "trunc" to "TRUNCATE TABLE \u00A6;",
        )
        add(
            "yaml",
            "dc" to "services:\n\tweb:\n\t\timage: \u00A6\n\t\tports:\n\t\t\t- \"80:80\"",
            "gha" to "name: CI\non: [push]\njobs:\n\tbuild:\n\t\truns-on: ubuntu-latest\n\t\tsteps:\n\t\t\t- uses: actions/checkout@v4\n\t\t\t- run: \u00A6",
            "deploy" to "apiVersion: apps/v1\nkind: Deployment\nmetadata:\n\tname: \u00A6\nspec:\n\treplicas: 1",
        )
        add(
            "xml",
            "xml" to "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n\u00A6",
            "cdata" to "<![CDATA[\u00A6]]>",
            "cmt" to "<!-- \u00A6 -->",
            "ll" to "<LinearLayout\n\tandroid:layout_width=\"match_parent\"\n\tandroid:layout_height=\"wrap_content\"\n\tandroid:orientation=\"vertical\">\n\t\u00A6\n</LinearLayout>",
            "tv" to "<TextView\n\tandroid:layout_width=\"wrap_content\"\n\tandroid:layout_height=\"wrap_content\"\n\tandroid:text=\"\u00A6\" />",
            "btn" to "<Button\n\tandroid:layout_width=\"wrap_content\"\n\tandroid:layout_height=\"wrap_content\"\n\tandroid:text=\"\u00A6\" />",
        )
        add(
            "html",
            "html5 doc" to "<!DOCTYPE html>\n<html lang=\"en\">\n<head>\n\t<meta charset=\"UTF-8\">\n\t<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n\t<title>\u00A6</title>\n</head>\n<body>\n\t\n</body>\n</html>",
            "link" to "<link rel=\"stylesheet\" href=\"\u00A6\">",
            "script" to "<script src=\"\u00A6\"></script>",
            "scripti" to "<script>\n\t\u00A6\n</script>",
            "style" to "<style>\n\t\u00A6\n</style>",
            "meta" to "<meta name=\"\u00A6\" content=\"\">",
            "img" to "<img src=\"\u00A6\" alt=\"\">",
            "anchor" to "<a href=\"\u00A6\"></a>",
            "ul" to "<ul>\n\t<li>\u00A6</li>\n</ul>",
            "ol" to "<ol>\n\t<li>\u00A6</li>\n</ol>",
            "table" to "<table>\n\t<tr>\n\t\t<td>\u00A6</td>\n\t</tr>\n</table>",
            "form" to "<form action=\"\u00A6\" method=\"post\">\n\t\n</form>",
            "input" to "<input type=\"text\" name=\"\u00A6\">",
            "btn" to "<button type=\"button\">\u00A6</button>",
            "select" to "<select>\n\t<option value=\"\u00A6\"></option>\n</select>",
        )
        add(
            "css",
            "flex" to "display: flex;\n\u00A6",
            "center" to "display: flex;\nalign-items: center;\njustify-content: center;\u00A6",
            "grid" to "display: grid;\ngrid-template-columns: repeat(3, 1fr);\ngap: 16px;\u00A6",
            "abs" to "position: absolute;\ntop: 0;\nleft: 0;\u00A6",
            "rel" to "position: relative;\u00A6",
            "fixed" to "position: fixed;\ntop: 0;\nleft: 0;\u00A6",
            "trans" to "transition: all 0.3s ease;\u00A6",
            "media" to "@media (max-width: 768px) {\n\t\u00A6\n}",
            "kf" to "@keyframes \u00A6name {\n\tfrom {\n\t\t\n\t}\n\tto {\n\t\t\n\t}\n}",
            "root" to ":root {\n\t--\u00A6color: #3574f0;\n}",
            "shadow" to "box-shadow: 0 2px 8px rgba(0, 0, 0, 0.2);\u00A6",
            "reset" to "* {\n\tbox-sizing: border-box;\n\tmargin: 0;\n\tpadding: 0;\n}",
            "ell" to "overflow: hidden;\ntext-overflow: ellipsis;\nwhite-space: nowrap;\u00A6",
        )
        add(
            "json",
            "pkg" to "{\n\t\"name\": \"\u00A6\",\n\t\"version\": \"1.0.0\",\n\t\"scripts\": {\n\t\t\"start\": \"\"\n\t}\n}",
        )
        add(
            "md",
            "link" to "[\u00A6](url)",
            "img" to "![\u00A6](url)",
            "code" to "```\n\u00A6\n```",
            "table" to "| \u00A6 |  |\n| --- | --- |\n|  |  |",
            "todo" to "- [ ] \u00A6",
        )
    }

    /** `LK` in snip.mjs: kind → alias → template. */
    val templatesByKind: Map<String, Map<String, String>> = table.byKind

    fun template(kind: String, abbreviation: String): String? = table.byKind[kind]?.get(abbreviation)

    fun hasAbbreviation(kind: String, abbreviation: String): Boolean = template(kind, abbreviation) != null

    fun indentUnit(kind: String): String = INDENT[kind] ?: "  "

    /** Port of `expand(s, k, ind)`. */
    fun expand(template: String, kind: String, indent: String): Expanded {
        val expanded = template.replace("\n", "\n$indent").replace("\t", indentUnit(kind))
        val cursor = expanded.indexOf(CURSOR_MARK)
        return if (cursor < 0) {
            Expanded(expanded, expanded.length)
        } else {
            Expanded(expanded.replaceFirst(CURSOR_MARK.toString(), ""), cursor)
        }
    }
}
