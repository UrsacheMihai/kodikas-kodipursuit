import com.sun.source.doctree.*;
import com.sun.source.util.DocTrees;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.*;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.*;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.ElementFilter;
import jdk.javadoc.doclet.*;

/**
 * Builds the Pursuit documentation: the guide pages in site/pages, one page for every public class, and the
 * search list. The JDK's javadoc runs it, so it knows every class. Any broken link or missing example stops it.
 */
public class Site implements Doclet {
    static final Pattern MARK = Pattern.compile("// doc:begin (\\w+)\\R(.*?)[ \\t]*// doc:end", Pattern.DOTALL);
    final Path docs = Paths.get(System.getProperty("docs"));
    final Path site = docs.resolve("site");
    final Path tests = docs.resolve("../src/test/java/org/kodikas/ftclib").normalize();
    final List<String> problems = new ArrayList<>();
    final Map<String, String> examples = new LinkedHashMap<>();
    final Map<String, String> imports = new TreeMap<>();
    final Map<String, String> briefs = new LinkedHashMap<>();
    final Map<String, String> explain = new LinkedHashMap<>();  // "math.Pose2d" -> plain words
    final Map<String, String> explainRo = new LinkedHashMap<>();
    final Map<String, String> commentsRo = new LinkedHashMap<>(); // English comment of the library -> Romanian
    final Set<String> usedComments = new HashSet<>(), missing = new LinkedHashSet<>();
    final Map<String, Map<String, String>> wordAt = Map.of("en", new LinkedHashMap<>(), "ro", new LinkedHashMap<>()); // word of the word list -> its address
    final Map<String, Pattern> inText = new HashMap<>();        // finds the words of the first table in the text
    final Map<String, String> shownOn = new HashMap<>();        // class of an example -> the pages that show it
    final Map<String, String> allVars = new HashMap<>();        // variable in any example -> its class
    final Map<String, TypeElement> classes = new TreeMap<>();   // "math.Pose2d" -> class
    final Map<String, String> bySimple = new HashMap<>();       // "Pose2d" -> "math.Pose2d"
    static final String HOME = "https://kodikas-pursuit-reimagined.kodikas.site/", CODE = "https://github.com/UrsacheMihai/kodikas-kodipursuit";
    List<String[]> nav = new ArrayList<>();                     // group, slug, title
    List<String[]> navRo = new ArrayList<>();                   // the same in Romanian
    final Map<String, String> briefsRo = new LinkedHashMap<>();
    final Map<String, String> words = new LinkedHashMap<>();    // English interface word -> Romanian
    final Set<String> usedWords = new HashSet<>();
    final Set<String> written = new HashSet<>();
    final Map<String, Set<String>> anchors = new HashMap<>();
    final List<String[]> links = new ArrayList<>();             // from page, href
    final StringBuilder index = new StringBuilder(), indexRo = new StringBuilder();
    DocTrees trees;
    javax.lang.model.util.Types types;

    public void init(Locale locale, Reporter reporter) { }
    public String getName() { return "Pursuit site"; }
    public Set<? extends Option> getSupportedOptions() { return Set.of(); }
    public SourceVersion getSupportedSourceVersion() { return SourceVersion.latest(); }

    public boolean run(DocletEnvironment env) {
        try {
            build(env);
        } catch (Exception e) {
            e.printStackTrace();
            return false;
        }
        for (String p : problems) System.err.println("PROBLEM " + p);
        System.out.println(written.size() + " pages, " + classes.size() + " classes, " + examples.size() + " examples, "
                + problems.size() + " problems");
        return problems.isEmpty();
    }

    void build(DocletEnvironment env) throws Exception {
        trees = env.getDocTrees();
        types = env.getTypeUtils();
        for (TypeElement t : ElementFilter.typesIn(env.getIncludedElements())) {
            if (t.getEnclosingElement().getKind() != ElementKind.PACKAGE || !t.getModifiers().contains(Modifier.PUBLIC)) continue;
            String pack = t.getEnclosingElement().toString();
            String key = pack.substring(pack.lastIndexOf('.') + 1) + "." + t.getSimpleName();
            if (classes.put(key, t) != null) problems.add("Two classes are called " + key);
            Element parent = env.getTypeUtils().asElement(t.getSuperclass());
            if (parent != null && parent.toString().startsWith("org.kodikas") && !parent.getModifiers().contains(Modifier.PUBLIC)) problems.add(key + " inherits from a class that has no page");
            // Two classes are called KodiOpMode. People mean the one for the robot.
            if (!bySimple.containsKey(t.getSimpleName().toString()) || key.startsWith("hardware.")) bySimple.put(t.getSimpleName().toString(), key);
        }
        for (String file : List.of("DocExamplesTest.java", "DocLessonsTest.java", "DocReferenceTest.java", "DocWorkshopTest.java")) readExamples(tests.resolve(file));
        pairs("classes.txt", briefs);
        pairs("classes-ro.txt", briefsRo);
        pairs("words-ro.txt", words);
        for (String key : classes.keySet()) if (!briefs.containsKey(key)) problems.add("classes.txt has no line for " + key);
        for (String key : briefs.keySet()) if (!classes.containsKey(key)) problems.add("classes.txt names the unknown class " + key);
        if (!briefs.keySet().equals(briefsRo.keySet())) problems.add("classes.txt and classes-ro.txt do not name the same classes");
        Matcher said = Pattern.compile("\\bT\\('((?:[^'\\\\]|\\\\.)*)'\\)|\\{\\{([^}]+)\\}\\}").matcher(read(site.resolve("site.js")));
        while (said.find()) t("ro", said.group(1) != null ? said.group(1) : said.group(2));
        parts("explain.md", explain);
        parts("explain-ro.md", explainRo);
        for (String key : classes.keySet()) if (explain.getOrDefault(key, "").length() < 120) problems.add("explain.md does not explain " + key);
        for (String key : explain.keySet()) if (!classes.containsKey(key)) problems.add("explain.md explains the unknown class " + key);
        for (String key : explain.keySet()) sameText("explain-ro.md, " + key, shapeOf(explain.get(key)), shapeOf(explainRo.getOrDefault(key, "")));
        readComments();
        nav = readNav("nav.txt");
        navRo = readNav("nav-ro.txt");
        if (!order(nav).equals(order(navRo))) problems.add("nav.txt and nav-ro.txt do not list the same pages in the same groups");
        for (var w : words.entrySet()) if (w.getValue().contains("\"") || !tags(w.getKey()).equals(tags(w.getValue()))) problems.add("words-ro.txt: use no straight quotes, and only the tags of the English text, in: " + w.getKey());
        readWords("en");
        readWords("ro");
        findMembers();
        findExamples();
        for (String folder : List.of("api", "pages", "ro")) clear(docs.resolve(folder));
        for (int i = 0; i < nav.size(); i++) { guide(i, "en"); guide(i, "ro"); sameShape(nav.get(i)[1]); }
        for (String key : classes.keySet()) { classPage(key, "en"); classPage(key, "ro"); }
        write("pages/data.js", "window.INDEX=[" + index + "];");
        write("ro/pages/data.js", "window.WORDS={" + words.entrySet().stream().map(w -> js(w.getKey()) + ":" + js(w.getValue())).collect(Collectors.joining(",")) + "};window.INDEX=[" + indexRo + "];");
        for (String name : List.of("site.css", "site.js", "logo.svg", "icon.svg")) Files.copy(site.resolve(name), docs.resolve("pages/" + name), StandardCopyOption.REPLACE_EXISTING);
        for (String[] link : links) check(link[0], link[1]);
        for (String name : examples.keySet()) if (!used.contains(name)) problems.add("no page shows the example " + name);
        for (String word : words.keySet()) if (!usedWords.contains(word)) problems.add("words-ro.txt has a line nobody uses: " + word);
        for (String text : commentsRo.keySet()) if (!usedComments.contains(text)) problems.add("api-ro.txt has a text nobody uses: " + text);
        Path list = Paths.get(System.getProperty("java.io.tmpdir"), "ftclib-docs-missing.txt");
        Files.write(list, String.join("\n= \n\n", missing).getBytes(StandardCharsets.UTF_8));
        if (!missing.isEmpty()) problems.add("api-ro.txt has no Romanian for " + missing.size() + " comments. They are listed in " + list);
    }

    void parts(String file, Map<String, String> into) throws Exception {
        for (String part : read(site.resolve(file)).split("(?m)^## ")) {
            int at = part.indexOf('\n');
            if (at > 0) into.put(part.substring(0, at).trim(), part.substring(at + 1).trim());
        }
    }

    /** Every comment of the library once: a line in English, then "= " and the same in Romanian. */
    void readComments() throws Exception {
        String en = "";
        for (String line : read(site.resolve("api-ro.txt")).split("\n")) {
            if (line.isBlank()) continue;
            if (!line.startsWith("= ")) { if (!en.isEmpty()) problems.add("api-ro.txt has no Romanian after: " + en); en = line.trim(); continue; }
            String ro = line.substring(2).trim();
            if (en.isEmpty()) problems.add("api-ro.txt has no English before: " + ro);
            else if (commentsRo.put(en, ro) != null) problems.add("api-ro.txt has this twice: " + en);
            if (!atoms(en).equals(atoms(ro))) problems.add("api-ro.txt: the code words, formulas or tags differ in: " + en);
            en = "";
        }
    }

    static final Pattern ATOM = Pattern.compile("<a [^>]*>.*?</a>|<code>.*?</code>|<span class=\"?math[^>]*>.*?</span>", Pattern.DOTALL);

    static List<String> atoms(String text) { return Pattern.compile("`[^`]*`|\\$[^$]*\\$|<[^>]*>").matcher(text).results().map(MatchResult::group).sorted().collect(Collectors.toList()); }

    /** The Romanian text of a comment. Code words, links and formulas are kept from the English one. */
    String translate(String html, Page page) {
        if (!page.lang.equals("ro") || strip(html).isBlank()) return html;
        Map<String, Deque<String>> kept = new HashMap<>();
        Matcher m = ATOM.matcher(html);
        StringBuilder text = new StringBuilder();
        while (m.find()) {
            String mark = m.group().startsWith("<span") ? "$" : "`", shown = mark + m.group().replaceAll("<[^>]+>", "").replaceAll("\\s+", " ") + mark;
            kept.computeIfAbsent(shown, k -> new ArrayDeque<>()).add(m.group());
            m.appendReplacement(text, Matcher.quoteReplacement(shown));
        }
        String en = m.appendTail(text).toString().replaceAll("\\s+", " ").trim(), ro = commentsRo.get(en);
        usedComments.add(en);
        if (ro == null) { missing.add(en); return html; }
        Matcher back = Pattern.compile("`[^`]*`|\\$[^$]*\\$").matcher(ro);
        StringBuilder out = new StringBuilder();
        while (back.find()) {
            Deque<String> same = kept.get(back.group());
            back.appendReplacement(out, Matcher.quoteReplacement(same == null || same.isEmpty() ? back.group() : same.size() > 1 ? same.poll() : same.peek()));
        }
        return back.appendTail(out).toString();
    }

    // ---------------------------------------------------------------- word list

    static String wordId(String cell) { return "w-" + java.text.Normalizer.normalize(cell, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", ""); }

    /** Romanian words that mean something else in most sentences. */
    static final Set<String> ORDINARY = Set.of("joc", "rest");

    void readWords(String lang) throws Exception {
        boolean ro = lang.equals("ro"), first = true;
        List<String> found = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        int row = 0;
        for (String line : read(site.resolve(ro ? "pages-ro/words.md" : "pages/words.md")).split("\n")) {
            if (!line.startsWith("|")) { if (row > 0) first = false; row = 0; continue; }
            if (row++ == 0 || line.matches("[|\\- ]+")) continue;
            String cell = line.split("\\|")[1].trim(), id = wordId(cell);
            if (!ids.add(id)) problems.add("words.md has two rows with the address " + id);
            for (String word : cell.replace("`", "").split("[,()]")) {
                if (word.isBlank()) continue;
                wordAt.get(lang).putIfAbsent(word.trim().toLowerCase(Locale.ROOT), (ro ? "ro/" : "") + "pages/words.html#" + id);
                if (first && !ORDINARY.contains(word.trim())) found.add(word.trim());
            }
        }
        found.sort((a, b) -> b.length() - a.length());
        inText.put(lang, Pattern.compile("(?<![\\p{L}\\p{N}_-])(?:" + found.stream().map(w -> {
            if (w.length() < 4 || w.equals("AprilTag")) return "(" + Pattern.quote(w) + ")";
            String stem = ro && w.length() > 4 ? w.replaceFirst("[ăaeu]$", "") : w;
            return "(?iu:(" + Pattern.quote(stem) + "))" + (ro ? "(?:ă|a|e|ea|ei|ele|elor|i|ii|ile|ilor|u|ul|ului|uri|urile|urilor|le|lor|l|lui|-ul|-ului|-uri|-urile|-urilor)?" : "(?:s|es)?");
        }).collect(Collectors.joining("|")) + ")(?![\\p{L}\\p{N}_])"));
        for (String w : found) if (ro && w.length() > 4) wordAt.get(lang).putIfAbsent(w.replaceFirst("[ăaeu]$", "").toLowerCase(Locale.ROOT), wordAt.get(lang).get(w.toLowerCase(Locale.ROOT)));
    }

    /** The first use of every word of the word list in each part of a page leads to its row. */
    String terms(String html, Page page) {
        if (page.url.endsWith("pages/words.html")) return html;
        StringBuilder out = new StringBuilder();
        Set<String> seen = new HashSet<>();
        Deque<String> quiet = new ArrayDeque<>();
        Matcher tag = Pattern.compile("<(/?)([a-z][a-z0-9]*)[^>]*>").matcher(html);
        int at = 0;
        while (true) {
            boolean more = tag.find();
            String text = html.substring(at, more ? tag.start() : html.length());
            if (quiet.isEmpty() && !text.isBlank()) {
                Matcher word = inText.get(page.lang).matcher(text);
                while (word.find()) {
                    String key = "";
                    for (int g = 1; g <= word.groupCount(); g++) if (word.group(g) != null) key = word.group(g).toLowerCase(Locale.ROOT);
                    String to = wordAt.get(page.lang).get(key);
                    if (to != null && seen.add(to)) { links.add(new String[] {page.url, to}); word.appendReplacement(out, Matcher.quoteReplacement("<a class=term href=\"" + page.root + to + "\">" + word.group() + "</a>")); }
                }
                word.appendTail(out);
            } else out.append(text);
            if (!more) return out.toString();
            out.append(tag.group());
            at = tag.end();
            String name = tag.group(2);
            if (tag.group(1).isEmpty() && name.matches("h[1-4]")) seen.clear();
            if (!name.matches("a|code|pre|h[1-4]|figure|button|dt|th|svg|script|span")) continue;
            if (tag.group(1).isEmpty()) quiet.push(name); else quiet.remove(name);
        }
    }

    void pairs(String file, Map<String, String> into) throws Exception {
        for (String line : read(site.resolve(file)).split("\n")) {
            int at = line.indexOf(" = ");
            if (at > 0) into.put(line.substring(0, at).trim(), line.substring(at + 3).trim());
            if (!line.isBlank() && (at <= 0 || line.substring(at + 3).isBlank())) problems.add(file + " has an empty line for " + line);
        }
    }

    /** The slugs, with a mark where a new group begins. */
    static String order(List<String[]> list) {
        String out = "", last = "";
        for (String[] n : list) { out += (n[0].equals(last) ? " " : " / ") + n[1]; last = n[0]; }
        return out;
    }

    static List<String> tags(String text) { return Pattern.compile("<[^>]*>?|&").matcher(text).results().map(MatchResult::group).collect(Collectors.toList()); }

    List<String[]> readNav(String file) throws Exception {
        List<String[]> out = new ArrayList<>();
        String group = "";
        for (String line : read(site.resolve(file)).split("\n")) {
            if (line.isBlank()) continue;
            if (!line.startsWith(" ")) group = line.trim();
            else { String[] p = line.trim().split("\\s*\\|\\s*"); out.add(new String[] {group, p[0], p[1]}); }
        }
        return out;
    }


    /** A word of the page frame in the language of the page. A missing translation stops the build. */
    String t(String lang, String word) {
        if (lang.equals("en")) return word;
        usedWords.add(word);
        if (!words.containsKey(word)) problems.add("words-ro.txt does not translate: " + word);
        return words.getOrDefault(word, word);
    }

    /** Both languages of a page must have the same parts, examples, table rows and code words, so none can fall behind. */
    void sameShape(String slug) throws Exception {
        if (slug.equals("classes")) return;
        sameText("pages-ro/" + slug + ".md", shapeOf(read(site.resolve("pages/" + slug + ".md"))), shapeOf(read(site.resolve("pages-ro/" + slug + ".md"))));
    }

    void sameText(String file, String en, String ro) {
        if (en.equals(ro)) return;
        String[] a = en.split("\n"), b = ro.split("\n");
        int i = 0;
        while (i < a.length && i < b.length && a[i].equals(b[i])) i++;
        problems.add(file + " differs from the English text: " + (i < a.length ? a[i] : "nothing") + " / " + (i < b.length ? b[i] : "nothing"));
    }

    static String shapeOf(String text) {
        StringBuilder out = new StringBuilder();
        List<String> code = new ArrayList<>();
        boolean raw = false, para = false;
        for (String line : text.split("\n")) {
            if (line.startsWith("```")) raw = !raw;
            Matcher kind = Pattern.compile("^(#+ |> |- |\\d+\\. |\\||```|:::.*|@(?:code|demo) \\w+|@cards)").matcher(line);
            if (raw) out.append(line.startsWith("```") ? "```" : line).append('\n');
            else if (kind.find()) out.append(kind.group(1)).append('\n');
            else if (line.matches("[^|]+\\| \\S+ \\|.*")) out.append("card ").append(line.split("\\s*\\|\\s*")[1].replaceFirst("#.*", "")).append('\n');
            else if (!line.isBlank() && !para) out.append("text\n");
            para = !line.isBlank() && !raw && !line.matches("(#+ |> |- |\\d+\\. |\\||```|:::|@).*");
            Matcher to = Pattern.compile("\\]\\(([^)#]*)[^)]*\\)").matcher(line);
            while (!raw && to.find()) out.append("link ").append(to.group(1)).append('\n');
            Matcher word = Pattern.compile("`([^`]+)`").matcher(line);
            while (!raw && word.find()) code.add(word.group(1));
        }
        Collections.sort(code);
        return out + String.join("\n", code);
    }

    // ---------------------------------------------------------------- examples

    final Set<String> used = new HashSet<>();

    void readExamples(Path file) throws Exception {
        String text = read(file);
        Matcher im = Pattern.compile("(?m)^import (?!static|java\\.io|java\\.nio|java\\.util\\.regex)([\\w.]+\\.(\\w+));").matcher(text);
        while (im.find()) imports.put(im.group(2), im.group(1));
        Matcher m = MARK.matcher(text);
        while (m.find()) if (examples.put(m.group(1), forReaders(cut(m.group(2)))) != null) problems.add("two examples are called " + m.group(1));
    }

    /** In the tests every example is a nested class. A reader puts it in a file of its own. */
    static String forReaders(String code) {
        Matcher op = Pattern.compile("^abstract static class (\\w+)").matcher(code);
        if (op.find()) {
            String kind = op.group(1).contains("Auto") ? "Autonomous" : "TeleOp";
            return "@" + kind + "(name = \"" + op.group(1) + "\")\npublic class " + op.group(1) + code.substring(op.end());
        }
        return code.replaceFirst("^static final class", "public final class").replaceFirst("(?m)^public static class", "public class");
    }

    static String cut(String body) {
        String[] lines = body.split("\n");
        int indent = lines[0].length() - lines[0].stripLeading().length();
        return Arrays.stream(lines).map(l -> l.length() > indent ? l.substring(indent) : l.trim()).collect(Collectors.joining("\n")).trim();
    }

    static final Pattern OWN = Pattern.compile("(?m)^(?:(?:public|final|abstract|static) )*(?:class|interface|enum) (\\w+)");
    static final Pattern VAR = Pattern.compile("\\b([A-Z]\\w*)(?:<[^<>]*>)?(?:\\.\\.\\.|\\[\\])?\\s+([a-z]\\w*)\\s*(?=[=;,):])");

    /** Which page shows which class of an example, and which class a variable name stands for in the examples. */
    void findExamples() throws Exception {
        for (String[] n : nav) {
            if (n[1].equals("classes")) continue;
            Matcher m = Pattern.compile("(?m)^@code (\\w+)").matcher(read(site.resolve("pages/" + n[1] + ".md")));
            while (m.find()) {
                Matcher own = OWN.matcher(examples.getOrDefault(m.group(1), ""));
                while (own.find()) if (!bySimple.containsKey(own.group(1))) shownOn.merge(own.group(1), n[1], (a, b) -> List.of(a.split(" ")).contains(b) ? a : a + " " + b);
            }
        }
        for (String code : examples.values()) {
            Matcher own = OWN.matcher(code);
            while (own.find()) varsIn.computeIfAbsent(own.group(1), k -> new HashMap<>()).putAll(vars(bare(code)));
        }
        for (String code : examples.values()) vars(bare(code)).forEach((name, type) -> allVars.merge(name, type, (a, b) -> a.equals(b) ? a : ""));
    }

    static Map<String, String> vars(String code) {
        Map<String, String> out = new HashMap<>();
        Matcher m = VAR.matcher(code);
        while (m.find()) out.merge(m.group(2), m.group(1), (a, b) -> a.equals(b) ? a : "");
        return out;
    }

    TypeElement typeOf(String name) { return bySimple.containsKey(name) ? classes.get(bySimple.get(name)) : nested.get(name); }

    final Map<String, TypeElement> nested = new HashMap<>();   // "PriorityTier" -> the class inside PowerBudgeter, when only one has this name
    final Map<String, Set<String>> named = new HashMap<>();    // name of a method or field -> every address it could mean

    void findMembers() {
        Set<String> twice = new HashSet<>();
        for (var c : classes.entrySet()) if (c.getKey().equals(bySimple.get(c.getValue().getSimpleName().toString()))) {
            for (Element e : c.getValue().getEnclosedElements()) {
                String name = e.getSimpleName().toString();
                if (!e.getModifiers().contains(Modifier.PUBLIC) || !(e instanceof TypeElement)) { if (open(e, c.getValue()) && e.getKind() != ElementKind.CONSTRUCTOR) named.computeIfAbsent(name, k -> new TreeSet<>()).add(addressOf(c.getValue(), name)); continue; }
                if (nested.put(name, (TypeElement) e) != null) twice.add(name);
                for (Element in : e.getEnclosedElements()) if (open(in, (TypeElement) e) && in.getKind() != ElementKind.CONSTRUCTOR) named.computeIfAbsent(in.getSimpleName().toString(), k -> new TreeSet<>()).add(addressOf((TypeElement) e, in.getSimpleName().toString()));
            }
        }
        nested.keySet().removeAll(twice);
        nested.keySet().removeAll(bySimple.keySet());
    }

    boolean known(Element e) { return e instanceof TypeElement && (classes.containsValue(e) || classes.containsValue(e.getEnclosingElement())); }

    /** The address of a class, or of one of its members. A member of a class inside another one that shares its name leads to the inner class. */
    String addressOf(TypeElement type, String member) {
        if (classes.containsValue(type)) return "api/" + keyOf(type) + ".html" + (member.isEmpty() ? "" : "#" + member);
        TypeElement outer = (TypeElement) type.getEnclosingElement();
        long same = outer.getEnclosedElements().stream().filter(e -> e.getSimpleName().contentEquals(member) || e instanceof TypeElement && e.getEnclosedElements().stream().anyMatch(in -> in.getSimpleName().contentEquals(member) && open(in, (TypeElement) e) && !e.equals(type))).count();
        return "api/" + keyOf(outer) + ".html#" + (member.isEmpty() || same > 0 ? type.getSimpleName() : member);
    }

    /** The library class in front of the dot at this place of an example, or null when the page cannot be sure. */
    TypeElement before(String code, int dot, Map<String, String> vars) {
        int end = dot;
        while (end > 0 && Character.isWhitespace(code.charAt(end - 1))) end--;
        if (end > 0 && code.charAt(end - 1) == ']') { while (end > 0 && code.charAt(end - 1) != '[') end--; end--; }
        boolean call = end > 0 && code.charAt(end - 1) == ')';
        if (call) {
            int deep = 0;
            do { end--; if (code.charAt(end) == ')') deep++; if (code.charAt(end) == '(') deep--; } while (end > 0 && deep > 0);
        }
        int from = end;
        while (from > 0 && Character.isJavaIdentifierPart(code.charAt(from - 1))) from--;
        if (from >= end) return null;
        String name = code.substring(from, end);
        if (!call) {
            return Character.isUpperCase(name.charAt(0)) ? typeOf(name) : typeOf(varType(code, from, name, vars));
        }
        if (code.substring(0, from).endsWith("new ")) return typeOf(name);
        if (from == 0 || code.charAt(from - 1) != '.') return null;
        ExecutableElement found = method(before(code, from - 1, vars), name);
        Element back = found == null ? null : types.asElement(found.getReturnType());
        return known(back) ? (TypeElement) back : null;
    }

    final Map<String, Map<String, String>> varsIn = new HashMap<>(); // class of an example -> its own variables

    /** The class name of a variable. In robot.drive only the variables of the class of robot count. */
    String varType(String code, int at, String name, Map<String, String> vars) {
        if (at == 0 || code.charAt(at - 1) != '.' || code.substring(0, at).matches("(?s).*\\bthis\\.")) {
            String type = vars.getOrDefault(name, allVars.getOrDefault(name, ""));
            if (!vars.containsKey(name) && System.getenv("DOCS_CHECK") != null) System.out.println("GUESSED " + name + " is a " + type);
            return type;
        }
        Matcher owner = Pattern.compile("(?<![\\w.)])(\\w+)\\.$").matcher(code.substring(0, at));
        if (!owner.find()) return "";
        return varsIn.getOrDefault(varType(code, owner.start(), owner.group(1), vars), Map.of()).getOrDefault(name, "");
    }

    /** The example without its comments and texts, at the same length, so that nobody reads a word from them. */
    static String bare(String code) {
        return Pattern.compile("(?<!:)//[^\\n]*|/\\*[\\s\\S]*?\\*/|\"(?:\\\\.|[^\"\\\\])*\"").matcher(code).replaceAll(m -> m.group().replaceAll("[^\\n]", " "));
    }

    /** A method of this class, or of a class or interface of the library above it. */
    ExecutableElement method(TypeElement type, String name) {
        if (!known(type)) return null;
        for (ExecutableElement e : ElementFilter.methodsIn(type.getEnclosedElements())) if (e.getSimpleName().contentEquals(name) && open(e, type)) return e;
        List<TypeMirror> up = new ArrayList<>(type.getInterfaces());
        up.add(type.getSuperclass());
        for (TypeMirror t : up) {
            Element parent = types.asElement(t);
            ExecutableElement e = parent instanceof TypeElement ? method((TypeElement) parent, name) : null;
            if (e != null) return e;
        }
        return null;
    }

    String keyOf(TypeElement t) { return classes.entrySet().stream().filter(e -> e.getValue().equals(t)).map(Map.Entry::getKey).findFirst().orElse(null); }


    /** The address that explains this word of a Java example, or null. */
    String about(int group, String word, String code, int at, Map<String, String> vars, List<TypeElement> parents, Page page) {
        String home = page.home, plain = wordAt.get(page.lang).get(word.toLowerCase(Locale.ROOT));
        if (group == 3 || group == 4) return plain;
        if (group == 6) {
            TypeElement type = typeOf(word);
            if (type != null) {
                boolean made = code.substring(0, at).endsWith("new ") && ElementFilter.constructorsIn(type.getEnclosedElements()).stream().anyMatch(e -> open(e, type) && !e.getParameters().isEmpty());
                return home + addressOf(type, "") + (made && classes.containsValue(type) ? "#new" : "");
            }
            if (shownOn.containsKey(word)) {
                List<String> pages = List.of(shownOn.get(word).split(" "));
                String here = page.url.replaceAll(".*/|\\.html", "");
                return home + "pages/" + (pages.contains(here) ? here : pages.get(0)) + ".html#code-" + word;
            }
            return plain;
        }
        if (group != 7) return null;
        boolean called = at > 0 && code.charAt(at - 1) == '.';
        for (TypeElement type : called ? Collections.singletonList(before(code, at - 1, vars)) : parents) {
            ExecutableElement e = method(type, word);
            if (e != null) return home + addressOf((TypeElement) e.getEnclosingElement(), word);
        }
        if (!called) return word.matches(".*[A-Z].*") ? plain : null;
        // A method of the FTC software or of Java, or of a class from another example.
        Matcher left = Pattern.compile("(\\w+)\\.$").matcher(code.substring(0, at));
        String owner = left.find() ? left.group(1) : "";
        if (!owner.isEmpty() && !Character.isUpperCase(owner.charAt(0))) owner = varType(code, left.start(1), owner, vars);
        if (code.startsWith("get(", at) && code.substring(at).matches("(?s)get\\(\\w+\\.class.*")) owner = "HardwareMap";
        String row = wordAt.get(page.lang).get((owner + "." + word).toLowerCase(Locale.ROOT));
        return row != null ? row : shownOn.containsKey(owner) ? about(6, owner, "", 0, vars, parents, page) : word.matches(".*[A-Z].*") ? plain : null;
    }

    String example(String name, String title, Page page) {
        String code = examples.get(name), lang = page.lang;
        if (code == null) { problems.add("no example called " + name); return ""; }
        used.add(name);
        String file = "";
        Matcher whole = Pattern.compile("(?m)^public (?:final )?class (\\w+)").matcher(code);
        if (whole.find()) {
            String own = whole.group(1);
            Set<String> need = new TreeSet<>();
            if (code.startsWith("@TeleOp")) need.add("com.qualcomm.robotcore.eventloop.opmode.TeleOp");
            if (code.startsWith("@Autonomous")) need.add("com.qualcomm.robotcore.eventloop.opmode.Autonomous");
            for (var e : imports.entrySet()) if (Pattern.compile("\\b" + e.getKey() + "\\b").matcher(code).find()) need.add(e.getValue());
            if (Pattern.compile("\\bFile\\b").matcher(code).find()) need.add("java.io.File");
            if (code.contains("assertEquals(")) need.add("static org.junit.Assert.assertEquals");
            file = "package org.firstinspires.ftc.teamcode;\n\n" + need.stream().map(n -> "import " + n + ";\n").collect(Collectors.joining()) + "\n" + code + "\n";
            if (title.isEmpty()) title = own + ".java";
        }
        String tail = file.isEmpty() ? "" : "<button class=copyfile data-file=\"" + attr(file) + "\">" + t(lang, "Copy whole file") + "</button>";
        String marks = "";
        Matcher own = OWN.matcher(code);
        while (own.find()) if (shownOn.containsKey(own.group(1)) && page.ids.add("code-" + own.group(1))) {
            marks += "<span class=mark id=\"code-" + own.group(1) + "\"></span>";
            Matcher note = Pattern.compile("/\\*\\*\\s*(.*?)\\s*\\*/\\s*$", Pattern.DOTALL).matcher(code.substring(0, own.start()));
            entry(own.group(1), t(lang, "Example"), page.url + "#code-" + own.group(1), t(lang, "A class from the example on the page") + " “" + page.title + "”." + (lang.equals("en") && note.find() ? " " + note.group(1).replaceAll("\\s*\\*\\s*", " ") : ""));
        }
        return "<figure class=code>" + marks + "<figcaption><span>" + esc(title.isEmpty() ? "Java" : title) + "</span>" + tail + "<button class=copy>" + t(lang, "Copy") + "</button></figcaption>"
                + "<pre><code data-example=\"" + name + "\">" + java(code, page) + "</code></pre></figure>\n";
    }

    static final Pattern TOKEN = Pattern.compile("((?<!:)//[^\\n]*|/\\*[\\s\\S]*?\\*/)|(\"(?:\\\\.|[^\"\\\\])*\"|'[^'\\n]*')|(@\\w+)|\\b(abstract|boolean|break|case|class|double|else|extends|false|final|for|if|implements|import|int|long|new|null|package|private|protected|public|return|static|super|this|true|void|while)\\b|\\b(\\d[\\d_.eEfL]*)\\b|\\b([A-Z]\\w*[a-z]\\w*)\\b|\\b(\\w+)(?=\\()");
    static final String[] KIND = {"", "c", "s", "a", "k", "n", "t", "f"};

    /** Colours an example. With a page, every word that is explained somewhere gets its card. */
    String java(String code, Page page) {
        StringBuilder out = new StringBuilder();
        String bare = bare(code);
        Map<String, String> vars = vars(bare);
        Matcher up = Pattern.compile("\\b(?:extends|implements) (\\w+)").matcher(bare);
        List<TypeElement> parents = new ArrayList<>();
        while (up.find()) if (typeOf(up.group(1)) != null) parents.add(typeOf(up.group(1)));
        for (TypeElement p : parents) for (VariableElement f : ElementFilter.fieldsIn(p.getEnclosedElements())) if (!f.getModifiers().contains(Modifier.PRIVATE)) vars.putIfAbsent(f.getSimpleName().toString(), shortType(f.asType()));
        vars.putIfAbsent("hardwareMap", "HardwareMap");
        vars.putIfAbsent("telemetryCompact", "TelemetryCompact");
        Matcher m = TOKEN.matcher(code);
        int at = 0;
        while (m.find()) {
            out.append(esc(code.substring(at, m.start())));
            for (int g = 1; g <= 7; g++) if (m.group(g) != null) {
                String to = page == null ? null : about(g, m.group(g), bare, m.start(), vars, parents, page);
                if (to != null && !to.equals(page.url)) links.add(new String[] {page.url, to});
                if (to == null || to.equals(page.url)) out.append("<i class=").append(KIND[g]).append(">").append(esc(m.group(g))).append("</i>");
                else if (g == 3 || g == 4) out.append("<i class=").append(KIND[g]).append(" data-h=\"").append(to).append("\">").append(esc(m.group(g))).append("</i>");
                else out.append("<a tabindex=-1 class=").append(KIND[g]).append(" href=\"").append(page.root).append(to).append("\">").append(esc(m.group(g))).append("</a>");
            }
            at = m.end();
        }
        return out.append(esc(code.substring(at))).toString();
    }

    // ---------------------------------------------------------------- guide pages

    void guide(int i, String lang) throws Exception {
        List<String[]> list = lang.equals("ro") ? navRo : nav;
        String slug = list.get(i)[1], title = list.get(i)[2];
        boolean home = slug.equals("index");
        Page page = new Page(urlOf(i, lang), title);
        if (home) page.search(title, "", t(lang, "A free robot library for FTC teams, by Kodikas Robotics #24032"));
        String body = slug.equals("classes") ? classList(page) : page.render(read(site.resolve((lang.equals("ro") ? "pages-ro/" : "pages/") + slug + ".md"))).replace("@wordmark", wordmark());
        StringBuilder foot = new StringBuilder("<div class=next>");
        if (i > 0) foot.append("<a href=\"").append(page.root).append(urlOf(i - 1, lang)).append("\"><small>").append(t(lang, "Back")).append("</small>").append(esc(list.get(i - 1)[2])).append("</a>");
        if (i + 1 < list.size()) foot.append("<a class=fwd href=\"").append(page.root).append(urlOf(i + 1, lang)).append("\"><small>").append(t(lang, "Next")).append("</small>").append(esc(list.get(i + 1)[2])).append("</a>");
        shell(page, home ? "home" : "", body + foot + "</div>");
    }

    String urlOf(int i, String lang) { return (lang.equals("ro") ? "ro/" : "") + (nav.get(i)[1].equals("index") ? "index.html" : "pages/" + nav.get(i)[1] + ".html"); }

    static final Map<String, String> PACKAGES = Map.of(
            "ballistics", "Shooting: distances, launch angles and aiming while the robot moves.",
            "calibration", "Finds the numbers of your own robot, such as where a camera or an odometry pod really sits.",
            "command", "Commands, buttons and subsystems, and the scheduler that runs them.",
            "drive", "Turns a wanted speed into wheel power for mecanum, X, H, tank and swerve drives.",
            "hardware", "Motors, servos, hubs, battery and Driver Station. Only these classes need the FTC SDK.",
            "logging", "Records a run, so you can look at it later.",
            "mechanism", "Ready-made lift and arm, and the PID they use.",
            "pursuit", "Paths and everything that follows them.",
            "localization", "Knows where the robot is on the field.",
            "math", "Positions, speeds and small calculations.");

    String classList(Page page) {
        page.lead = t(page.lang, "Pick a class to see all its methods. The hover card on any class name in this documentation shows the same line.");
        StringBuilder out = new StringBuilder("<h1>").append(esc(page.title)).append("</h1><p class=lead>").append(page.lead).append("</p>");
        page.search(page.title, "", page.lead);
        String last = "";
        for (String key : classes.keySet()) {
            String pack = key.substring(0, key.indexOf('.'));
            if (!pack.equals(last)) {
                if (!last.isEmpty()) out.append("</div>");
                String about = t(page.lang, PACKAGES.getOrDefault(pack, ""));
                if (about.isEmpty()) problems.add("Site.java does not describe the package " + pack);
                out.append(page.heading(2, pack)).append("<p>").append(about).append("</p><div class=classlist>");
                page.search(pack, pack, about);
                last = pack;
            }
            out.append("<a href=\"").append(page.root).append(page.home).append("api/").append(key).append(".html\"><b>").append(key.substring(pack.length() + 1)).append("</b><span>").append(page.inline((page.lang.equals("ro") ? briefsRo : briefs).getOrDefault(key, ""), false)).append("</span></a>");
        }
        return out + "</div>";
    }

    final class Page {
        final String url, title, root, lang, home;
        String lead = "";
        final List<String[]> toc = new ArrayList<>();
        final Set<String> ids = new HashSet<>();

        Page(String url, String title) {
            this.url = url;
            this.title = title;
            lang = url.startsWith("ro/") ? "ro" : "en";
            home = lang.equals("ro") ? "ro/" : "";
            root = "../".repeat((int) url.chars().filter(c -> c == '/').count());
            anchors.put(url, ids);
        }

        String id(String text) {
            String base = java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).replaceAll("<[^>]+>|&\\w+;|`", "").replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
            String id = base;
            for (int n = 2; !ids.add(id); n++) id = base + "-" + n;
            return id;
        }

        String heading(int level, String text) {
            String id = id(text);
            if (level < 4) toc.add(new String[] {String.valueOf(level), id, inline(text, false)});
            return "<h" + level + " id=\"" + id + "\">" + inline(text, true) + "<a class=anchor href=\"#" + id + "\" aria-label=\"" + t(lang, "Link to this part") + "\">#</a></h" + level + ">\n";
        }

        void search(String name, String anchor, String text) {
            if (text.isBlank() && anchor.isEmpty()) return;
            entry(name, title.equals(name) ? t(lang, "Guide") : title, url + (anchor.isEmpty() ? "" : "#" + anchor), text);
        }

        String render(String md) {
            StringBuilder out = new StringBuilder(), para = new StringBuilder(), words = new StringBuilder();
            String[] lines = md.split("\n", -1);
            String part = title, partId = "";
            Deque<String> open = new ArrayDeque<>();
            for (int i = 0; i < lines.length; i++) {
                String line = lines[i].stripTrailing();
                boolean plain = !(line.isEmpty() || line.matches("(#{1,4} |> |- |\\d+\\. |\\||```|@\\w|:::|<).*"));
                if (plain) { para.append(para.length() > 0 ? " " : "").append(line); words.append(' ').append(line); continue; }
                if (para.length() > 0) { out.append("<p>").append(inline(para.toString(), true)).append("</p>\n"); para.setLength(0); }
                if (line.isEmpty()) continue;
                if (line.startsWith("# ")) { out.append("<h1>").append(inline(line.substring(2), false)).append("</h1>\n"); continue; }
                if (line.startsWith("#")) {
                    int level = line.indexOf(' ');
                    search(part, partId, words.toString());
                    words.setLength(0);
                    part = line.substring(level + 1).replace("`", "");
                    out.append(heading(level, line.substring(level + 1)));
                    partId = toc.get(toc.size() - 1)[1];
                } else if (line.startsWith("> ")) {
                    if (lead.isEmpty()) lead = strip(inline(line.substring(2), false));
                    out.append("<p class=lead>").append(inline(line.substring(2), true)).append("</p>\n");
                    words.append(' ').append(line);
                } else if (line.matches("(- |\\d+\\. ).*")) {
                    boolean dash = line.startsWith("- ");
                    out.append(dash ? "<ul>" : "<ol>");
                    while (i < lines.length && lines[i].matches(dash ? "- .*" : "\\d+\\. .*")) {
                        words.append(' ').append(lines[i]);
                        out.append("<li>").append(inline(lines[i].replaceFirst("^(- |\\d+\\. )", ""), true)).append("</li>");
                        i++;
                    }
                    i--;
                    out.append(dash ? "</ul>\n" : "</ol>\n");
                } else if (line.startsWith("|")) {
                    out.append("<div class=table><table>");
                    boolean list = url.endsWith("pages/words.html");
                    for (int row = 0; i < lines.length && lines[i].startsWith("|"); i++, row++) {
                        if (lines[i].matches("[|\\- ]+")) continue;
                        words.append(' ').append(lines[i]);
                        String tag = row == 0 ? "th" : "td";
                        if (list && row > 0) {
                            String[] cells = lines[i].split("(?<!\\\\)\\|");
                            String id = wordId(cells[1].trim());
                            ids.add(id);
                            out.append("<tr id=\"").append(id).append("\">");
                            entry(cells[1].replace("`", "").trim(), t(lang, "Word"), url + "#" + id, cells[2].trim());
                        } else out.append("<tr>");
                        for (String cell : lines[i].strip().replaceAll("^\\||\\|$", "").split("(?<!\\\\)\\|")) out.append("<").append(tag).append(">").append(inline(cell.trim().replace("\\|", "|"), true)).append("</").append(tag).append(">");
                        out.append("</tr>");
                    }
                    i--;
                    out.append("</table></div>\n");
                } else if (line.startsWith("```")) {
                    String name = line.substring(3).trim();
                    StringBuilder code = new StringBuilder();
                    for (i++; !lines[i].startsWith("```"); i++) code.append(lines[i]).append('\n');
                    out.append("<figure class=code><figcaption><span>").append(esc(t(lang, name))).append("</span><button class=copy>").append(t(lang, "Copy")).append("</button></figcaption><pre><code>").append(name.endsWith("gradle") ? java(code.toString().trim(), null) : esc(code.toString().trim())).append("</code></pre></figure>\n");
                } else if (line.startsWith("@code ")) {
                    String[] p = line.substring(6).split(" ", 2);
                    out.append(example(p[0], p.length > 1 ? p[1] : "", this));
                } else if (line.startsWith("@demo ")) {
                    String name = line.substring(6).trim();
                    if (!demos.contains(name)) problems.add(url + " wants the unknown demo " + name);
                    out.append("<div class=demo data-demo=").append(name).append("></div>\n");
                } else if (line.startsWith("@cards")) {
                    out.append("<div class=cards>");
                    for (i++; i < lines.length && lines[i].contains("|"); i++) {
                        String[] p = lines[i].split("\\s*\\|\\s*");
                        out.append("<a href=\"").append(link(p[1])).append("\"><b>").append(inline(p[0], false)).append("</b><span>").append(inline(p[2], false)).append("</span></a>");
                    }
                    i--;
                    out.append("</div>\n");
                } else if (line.equals(":::")) {
                    out.append(open.pop());
                } else if (line.startsWith(":::")) {
                    String kind = line.substring(3).trim();
                    out.append("<div class=\"").append(kind.equals("steps") ? "steps" : "box " + kind).append("\">");
                    open.push("</div>\n");
                } else {
                    out.append(line).append('\n');
                }
            }
            if (para.length() > 0) out.append("<p>").append(inline(para.toString(), true)).append("</p>\n");
            search(part, partId, words.toString());
            if (!open.isEmpty()) problems.add(url + " leaves a ::: open");
            return out.toString();
        }

        String link(String href) {
            if (href.startsWith("http")) return href;
            if (!href.startsWith("#") && !href.contains(".html")) href = href.replaceFirst("(#|$)", ".html$1");
            String full = href.startsWith("#") ? url + href : href.startsWith("api/") ? home + href : home + (href.startsWith("index.html") ? "" : "pages/") + href;
            links.add(new String[] {url, full});
            return href.startsWith("#") ? href : root + full;
        }

        String inline(String text, boolean withLinks) {
            StringBuilder out = new StringBuilder();
            Matcher m = Pattern.compile("`([^`]+)`|\\*\\*(.+?)\\*\\*|\\[([^\\]]+)\\]\\(([^)]+)\\)").matcher(text);
            int at = 0;
            while (m.find()) {
                out.append(esc(text.substring(at, m.start())));
                if (m.group(1) != null) out.append(code(m.group(1), withLinks));
                else if (m.group(2) != null) out.append("<b>").append(inline(m.group(2), withLinks)).append("</b>");
                else if (withLinks) out.append("<a href=\"").append(attr(link(m.group(4)))).append("\">").append(inline(m.group(3), false)).append("</a>");
                else out.append(esc(m.group(3)));
                at = m.end();
            }
            return out.append(esc(text.substring(at))).toString();
        }

        String code(String text, boolean withLinks) {
            Matcher m = Pattern.compile("^(?:(command|hardware)\\.)?([A-Z]\\w+)(?:\\.(\\w+))?(\\(.*\\))?$").matcher(text);
            if (withLinks && m.find()) {
                String key = m.group(1) != null ? m.group(1) + "." + m.group(2) : bySimple.get(m.group(2));
                if (key != null && classes.containsKey(key)) {
                    String page = home + "api/" + key + ".html";
                    String anchor = "";
                    if (m.group(3) != null) {
                        boolean found = members(classes.get(key)).contains(m.group(3));
                        if (found) anchor = "#" + m.group(3); else problems.add(url + " names " + text + ", which does not exist");
                    }
                    if (!url.equals(page) || !anchor.isEmpty()) return "<a class=cls href=\"" + root + page + anchor + "\"><code>" + esc(text) + "</code></a>";
                }
            }
            // A class or word of Java or of the FTC software, or a class from an example.
            String word = text.replaceFirst("\\(.*", "");
            if (withLinks && !url.endsWith("pages/words.html") && !bySimple.containsKey(word)) {
                String to = wordAt.get(lang).get(word.toLowerCase(Locale.ROOT));
                if (shownOn.containsKey(word)) to = about(6, word, "", 0, Map.of(), List.of(), this);
                if (to != null && (word.matches("[A-Z@].*") || !url.contains("api/"))) { links.add(new String[] {url, to}); return "<a class=cls href=\"" + root + to + "\"><code>" + esc(text) + "</code></a>"; }
            }
            // On a class page, the name of one of its own methods or fields leads down to it.
            String own = text.replaceFirst("\\(.*", "");
            if (withLinks && url.contains("api/") && own.matches("[a-zA-Z]\\w+")) {
                String key = url.replaceAll("^(ro/)?api/|\\.html$", "");
                if (classes.containsKey(key) && members(classes.get(key)).contains(own)) return "<a class=cls href=\"#" + own + "\"><code>" + esc(text) + "</code></a>";
                if (System.getenv("DOCS_CHECK") != null) System.out.println("UNLINKED " + key + " " + text);
            }
            // The name of a method or field that only one class has.
            if (withLinks && own.matches("[a-z]\\w*") && (own.matches(".*[A-Z].*") || text.endsWith(")")) && named.getOrDefault(own, Set.of()).size() == 1) {
                String to = home + named.get(own).iterator().next();
                links.add(new String[] {url, to});
                return "<a class=cls href=\"" + root + to + "\"><code>" + esc(text) + "</code></a>";
            }
            return "<code>" + esc(text) + "</code>";
        }
    }

    static final Set<String> demos = Set.of("hero", "path", "drive", "loop", "button", "battery", "mirror", "field", "lift");

    Set<String> members(TypeElement type) {
        Set<String> names = new HashSet<>();
        for (Element e : type.getEnclosedElements()) if (open(e, type)) {
            names.add(e.getSimpleName().toString());
            if (e instanceof TypeElement) names.addAll(members((TypeElement) e));
        }
        return names;
    }

    // ---------------------------------------------------------------- class pages

    void classPage(String key, String lang) throws Exception {
        boolean ro = lang.equals("ro");
        String brief = (ro ? briefsRo : briefs).getOrDefault(key, "");
        TypeElement type = classes.get(key);
        String name = type.getSimpleName().toString(), pack = key.substring(0, key.indexOf('.'));
        Page page = new Page((ro ? "ro/" : "") + "api/" + key + ".html", name);
        StringBuilder out = new StringBuilder("<p class=crumb><a href=\"../pages/classes.html#" + pack + "\">" + pack + "</a></p><h1>" + name + "</h1>");
        out.append("<p class=lead>").append(page.inline(brief, true)).append("</p>");
        out.append("<pre class=sig><code>").append(java("import " + type.getQualifiedName() + ";", page)).append("</code></pre>");
        entry(name, pack, page.url, brief);
        out.append(page.render((ro ? explainRo : explain).getOrDefault(key, "")));
        String guides = (ro ? navRo : nav).stream().filter(n -> shows(n[1], name, key)).map(n -> "[" + n[2] + "](" + n[1] + ")").collect(Collectors.joining(", "));
        if (!guides.isEmpty()) out.append("<p class=used>").append(page.inline(t(lang, "Also in:") + " " + guides + ".", true)).append("</p>");
        String about = comment(type, page);
        if (about.isBlank()) problems.add(key + " has no comment above the class");
        out.append(page.heading(2, t(lang, "How it works inside"))).append("<div class=doc>").append(about).append("</div>");
        body(type, page, out, 2, name);
        page.lead = strip(page.inline(brief, false));
        shell(page, "api", out.toString());
    }

    boolean shows(String slug, String name, String key) {
        if (slug.equals("classes") || slug.equals("index")) return false;
        try {
            String text = read(site.resolve("pages/" + slug + ".md"));
            return bySimple.get(name).equals(key) ? Pattern.compile("`" + name + "[`.(]").matcher(text).find() : text.contains("`" + key);
        } catch (Exception e) { return false; }
    }

    void body(TypeElement type, Page page, StringBuilder out, int level, String owner) {
        List<VariableElement> fields = new ArrayList<>(), constants = new ArrayList<>(), values = new ArrayList<>();
        for (VariableElement f : ElementFilter.fieldsIn(type.getEnclosedElements())) {
            if (f.getKind() == ElementKind.ENUM_CONSTANT) values.add(f);
            else if (!open(f, type)) continue;
            else if (f.getConstantValue() != null || f.getModifiers().contains(Modifier.STATIC)) constants.add(f);
            else fields.add(f);
        }
        fieldTable("Values", values, page, out, level, owner);
        fieldTable("Fields", fields, page, out, level, owner);
        List<ExecutableElement> make = ElementFilter.constructorsIn(type.getEnclosedElements()).stream().filter(e -> open(e, type)).collect(Collectors.toList());
        List<ExecutableElement> methods = ElementFilter.methodsIn(type.getEnclosedElements()).stream().filter(e -> open(e, type)).filter(e -> type.getKind() != ElementKind.ENUM || !e.getSimpleName().toString().matches("values|valueOf")).collect(Collectors.toList());
        if (!make.isEmpty() && type.getKind() != ElementKind.ENUM) { out.append(page.heading(level, t(page.lang, "Creating one"))); for (ExecutableElement e : make) method(e, page, out, owner); }
        if (!methods.isEmpty()) { out.append(page.heading(level, t(page.lang, "Methods"))); for (ExecutableElement e : methods) method(e, page, out, owner); }
        fieldTable("Constants", constants, page, out, level, owner);
        for (TypeElement inner : ElementFilter.typesIn(type.getEnclosedElements())) {
            if (!inner.getModifiers().contains(Modifier.PUBLIC)) continue;
            String full = type.getSimpleName() + "." + inner.getSimpleName();
            String anchor = memberId(page, inner.getSimpleName().toString());
            page.toc.add(new String[] {"2", anchor, esc(full)});
            out.append("<h2 class=inner id=\"").append(anchor).append("\">").append(esc(full)).append("</h2><div class=doc>").append(comment(inner, page)).append("</div>");
            entry(full, t(page.lang, "Class"), page.url + "#" + anchor, strip(first(inner, page)));
            body(inner, page, out, 3, full);
        }
    }

    static boolean open(Element e, TypeElement type) {
        return e.getModifiers().contains(Modifier.PUBLIC) || type.getKind() == ElementKind.INTERFACE
                || (e.getModifiers().contains(Modifier.PROTECTED) && type.getSimpleName().contentEquals("KodiOpMode") && e.getKind() == ElementKind.METHOD);
    }

    String memberId(Page page, String name) {
        String id = name;
        for (int n = 2; !page.ids.add(id); n++) id = name + "-" + n;
        return id;
    }

    void fieldTable(String title, List<VariableElement> fields, Page page, StringBuilder out, int level, String owner) {
        if (fields.isEmpty()) return;
        boolean kinds = !title.equals("Values");
        out.append(page.heading(level, t(page.lang, title))).append("<div class=table><table class=fields><tr><th>").append(t(page.lang, "Name")).append("</th>").append(kinds ? "<th>" + t(page.lang, "Type") + "</th>" : "").append("<th>").append(t(page.lang, "Meaning")).append("</th></tr>");
        for (VariableElement f : fields) {
            String anchor = memberId(page, f.getSimpleName().toString());
            Object value = f.getConstantValue();
            out.append("<tr id=\"").append(anchor).append("\"><td><code>").append(soft(f.getSimpleName().toString())).append("</code></td>");
            if (kinds) out.append("<td><code>").append(java(shortType(f.asType()), page)).append("</code></td>");
            out.append("<td>").append(value == null ? "" : "<b class=val>" + esc(value.toString()) + "</b> ").append(comment(f, page)).append("</td></tr>");
            entry(owner + "." + f.getSimpleName(), t(page.lang, kinds ? "Field" : "Value"), page.url + "#" + anchor, strip(first(f, page)), kinds ? shortType(f.asType()) + " " + f.getSimpleName() : "");
        }
        out.append("</table></div>");
    }

    static String soft(String name) { return name.replaceAll("(?<=[a-z0-9])(?=[A-Z])|(?<=_)", "<wbr>"); }

    void method(ExecutableElement e, Page page, StringBuilder out, String owner) {
        boolean make = e.getKind() == ElementKind.CONSTRUCTOR;
        String name = make ? e.getEnclosingElement().getSimpleName().toString() : e.getSimpleName().toString();
        String anchor = memberId(page, make ? "new" : name);
        out.append("<section class=member id=\"").append(anchor).append("\"><h4><code>").append(java(signature(e), page)).append("</code><a class=anchor href=\"#").append(anchor).append("\" aria-label=\"").append(t(page.lang, "Link to this method")).append("\">#</a></h4><div class=doc>").append(comment(e, page)).append("</div>");
        DocCommentTree doc = trees.getDocCommentTree(e);
        StringBuilder rows = new StringBuilder();
        if (doc != null) for (DocTree tag : doc.getBlockTags()) {
            if (tag instanceof ParamTree) rows.append("<dt><code>").append(((ParamTree) tag).getName()).append("</code></dt><dd>").append(translate(html(((ParamTree) tag).getDescription(), page), page)).append("</dd>");
            else if (tag instanceof ReturnTree) rows.append("<dt>").append(t(page.lang, "Returns")).append("</dt><dd>").append(translate(html(((ReturnTree) tag).getDescription(), page), page)).append("</dd>");
            else if (tag instanceof ThrowsTree) rows.append("<dt>").append(t(page.lang, "Error")).append("</dt><dd><code>").append(((ThrowsTree) tag).getExceptionName()).append("</code> ").append(translate(html(((ThrowsTree) tag).getDescription(), page), page)).append("</dd>");
        }
        if (rows.length() > 0) out.append("<dl>").append(rows).append("</dl>");
        out.append("</section>");
        entry(make ? "new " + name : owner + "." + name, t(page.lang, make ? "Constructor" : "Method"), page.url + "#" + anchor, strip(first(e, page)), signature(e).replaceAll("\\s+", " ").replace("( ", "("));
    }

    static String signature(ExecutableElement e) {
        boolean make = e.getKind() == ElementKind.CONSTRUCTOR;
        String head = make ? "new " + e.getEnclosingElement().getSimpleName() : (e.getModifiers().contains(Modifier.STATIC) ? "static " : "") + shortType(e.getReturnType()) + " " + e.getSimpleName();
        List<String> params = new ArrayList<>();
        for (int i = 0; i < e.getParameters().size(); i++) {
            String kind = shortType(e.getParameters().get(i).asType());
            if (e.isVarArgs() && i == e.getParameters().size() - 1) kind = kind.replaceAll("\\[\\]$", "...");
            params.add(kind + " " + e.getParameters().get(i).getSimpleName());
        }
        String flat = head + "(" + String.join(", ", params) + ")";
        return flat.length() <= 76 ? flat : head + "(\n    " + String.join(",\n    ", params) + ")";
    }

    static String shortType(TypeMirror t) { return t.toString().replaceAll("@\\S+ ", "").replaceAll("\\b(?:[a-z]\\w*\\.)+(?=[A-Z])", ""); }

    /** The comment above a class, method, field or value. Without one the documentation would have a gap, so the build stops. */
    String comment(Element e, Page page) {
        DocCommentTree doc = trees.getDocCommentTree(e);
        String text = doc == null ? "" : math(html(doc.getFullBody(), page));
        boolean free = e.getKind() == ElementKind.CONSTRUCTOR && ((ExecutableElement) e).getParameters().isEmpty();
        if ((strip(text).isBlank() || text.contains("{@inheritDoc")) && !free) problems.add(page.url + " does not explain " + e);
        return free && text.isBlank() ? "<p>" + t(page.lang, "Creates an empty one.") + "</p>" : translate(text, page);
    }

    String first(Element e, Page page) {
        DocCommentTree doc = trees.getDocCommentTree(e);
        if (doc == null) return "";
        if (page.lang.equals("en")) return math(html(doc.getFirstSentence(), page));
        String text = translate(math(html(doc.getFullBody(), page)), page).trim().split("(?<=.)<(?:p|ul|ol|pre|table)\\b")[0];
        Matcher end = Pattern.compile("[.!?](?=\\s+[\\p{Lu}<„])").matcher(text);
        return end.find() ? text.substring(0, end.end()) : text;
    }

    String html(List<? extends DocTree> parts, Page page) {
        StringBuilder out = new StringBuilder();
        for (DocTree part : parts) {
            if (part instanceof LiteralTree) {
                String text = ((LiteralTree) part).getBody().toString();
                out.append(part.getKind() == DocTree.Kind.CODE ? page.code(text, true) : esc(text));
            } else if (part instanceof LinkTree) {
                LinkTree link = (LinkTree) part;
                String ref = link.getReference().getSignature(), label = link.getLabel().isEmpty() ? "" : html(link.getLabel(), page);
                out.append(reference(ref, label, page));
            } else if (part instanceof StartElementTree || part instanceof EndElementTree || part instanceof EntityTree) {
                out.append(part);
            } else {
                out.append(part.toString().replace("<", "&lt;"));
            }
        }
        return math(out.toString());
    }

    String reference(String ref, String label, Page page) {
        String type = ref.contains("#") ? ref.substring(0, ref.indexOf('#')) : ref;
        String member = ref.contains("#") ? ref.substring(ref.indexOf('#') + 1).replaceAll("\\(.*", "") : "";
        String shown = label.isEmpty() ? esc((type.isEmpty() ? "" : type.replaceAll(".*\\.(?=[A-Z])", "") + (member.isEmpty() ? "" : ".")) + member) : label;
        String here = page.url.replaceAll("^(ro/)?api/|\\.html$", "");
        String key = type.isEmpty() ? here : null;
        if (key == null) {
            String[] names = type.split("\\.");
            for (String n : names) if (bySimple.containsKey(n)) { key = type.contains("command.KodiOpMode") ? "command.KodiOpMode" : bySimple.get(n); break; }
            if (key == null && members(classes.get(here)).contains(names[names.length - 1])) { key = here; if (member.isEmpty()) member = names[names.length - 1]; }
            else if (key != null && names.length > 1 && member.isEmpty() && members(classes.get(key)).contains(names[names.length - 1])) member = names[names.length - 1];
        }
        if (key == null || !classes.containsKey(key)) return "<code>" + shown + "</code>";
        String target = (key.equals(here) ? "" : key + ".html") + (members(classes.get(key)).contains(member) ? "#" + member : "");
        if (target.isEmpty()) return "<code>" + shown + "</code>";
        return "<a href=\"" + target + "\"><code>" + shown + "</code></a>";
    }

    // The comments in the library contain formulas in TeX. They become plain HTML here.
    static final Map<String, String> SIGNS = new LinkedHashMap<>();
    static {
        String[] s = {"operatorname", "", "displaystyle", "", "qquad", "\u2003", "quad", "\u2003", "theta", "\u03b8", "omega", "\u03c9", "alpha", "\u03b1", "beta", "\u03b2", "delta", "\u03b4", "Delta", "\u0394",
            "psi", "\u03c8", "phi", "\u03c6", "tau", "\u03c4", "kappa", "\u03ba", "lambda", "\u03bb", "sigma", "\u03c3", "partial", "\u2202", "sum", "\u2211", "int", "\u222b", "cdot", "\u00b7", "times", "\u00d7", "circ", "\u00b0",
            "pm", "\u00b1", "le", "\u2264", "ge", "\u2265", "ne", "\u2260", "approx", "\u2248", "in", "\u2208", "to", "\u2192", "arcsin", "arcsin", "sin", "sin", "cos", "cos", "arctan", "arctan", "max", "max", "min", "min", "infty", "\u221e", "left", "", "right", "", "dots", "\u2026", "ldots", "\u2026", "Vert", "\u2016", "mid", "|"};
        for (int i = 0; i < s.length; i += 2) SIGNS.put(s[i], s[i + 1]);
    }

    static String math(String text) {
        Matcher m = Pattern.compile("\\\\\\((.+?)\\\\\\)|\\\\\\[(.+?)\\\\\\]", Pattern.DOTALL).matcher(text);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            boolean block = m.group(2) != null;
            m.appendReplacement(out, Matcher.quoteReplacement((block ? "<span class=\"math block\">" : "<span class=math>") + tex(block ? m.group(2) : m.group(1)) + "</span>"));
        }
        return m.appendTail(out).toString();
    }

    static String tex(String t) {
        t = t.replaceAll("\\\\begin\\{\\w+\\}", "[").replaceAll("\\\\end\\{\\w+\\}", "]").replace("&amp;", " ").replace("\\\\", "; ").replace("\\|", "\u2016").replaceAll("\\\\[,;! ]", " ").replaceAll("\\\\bigl?|\\\\bigr", "");
        for (int i = 0; i < 6; i++) {
            t = t.replaceAll("\\\\(?:text|mathrm|operatorname)\\{([^{}]*)\\}", "$1").replaceAll("\\\\(?:mathbf|boldsymbol)\\{([^{}]*)\\}", "<b>$1</b>").replaceAll("\\\\mathbf ?(\\w)", "<b>$1</b>")
                 .replaceAll("\\\\dot\\{([^{}]*)\\}", "$1\u0307").replaceAll("\\\\hat\\{([^{}]*)\\}", "$1\u0302").replaceAll("\\\\bar\\{([^{}]*)\\}", "$1\u0304")
                 .replaceAll("\\\\sqrt\\{([^{}]*)\\}", "\u221a($1)").replaceAll("\\\\frac\\{([^{}]*)\\}\\{([^{}]*)\\}", "($1) / ($2)")
                 .replaceAll("\\^\\{([^{}]*)\\}", "<sup>$1</sup>").replaceAll("_\\{([^{}]*)\\}", "<sub>$1</sub>");
        }
        t = t.replaceAll("\\^\\\\circ", "\u00b0");
        Matcher m = Pattern.compile("\\\\([A-Za-z]+)").matcher(t);
        StringBuilder out = new StringBuilder();
        while (m.find()) m.appendReplacement(out, Matcher.quoteReplacement(SIGNS.getOrDefault(m.group(1), m.group(1))));
        t = m.appendTail(out).toString();
        return t.replaceAll("\\^([\\w+\\-\u2211])", "<sup>$1</sup>").replaceAll("_(\\w)", "<sub>$1</sub>").replaceAll("[{}]", "").replace("\\", "").trim();
    }

    // ---------------------------------------------------------------- page frame and files

    void shell(Page page, String kind, String body) throws Exception {
        StringBuilder side = new StringBuilder();
        String last = "", lang = page.lang;
        List<String[]> list = lang.equals("ro") ? navRo : nav;
        for (int i = 0; i < list.size(); i++) {
            String[] n = list.get(i);
            if (!n[0].equals(last)) side.append(last.isEmpty() ? "" : "</div>").append("<div class=group><b>").append(esc(last = n[0])).append("</b>");
            boolean here = urlOf(i, lang).equals(page.url) || (n[1].equals("classes") && kind.equals("api"));
            side.append("<a href=\"").append(page.root).append(urlOf(i, lang)).append(here ? "\" aria-current=page>" : "\">").append(esc(n[2])).append("</a>");
        }
        side.append("</div>");
        StringBuilder toc = new StringBuilder();
        for (String[] t : page.toc) toc.append("<a class=l").append(t[0]).append(" href=\"#").append(t[1]).append("\">").append(t[2]).append("</a>");
        String title = kind.equals("home") ? "Kodikas Pursuit Reimagined" : page.title + " | Pursuit";
        String about = kind.equals("home") ? t(lang, "A free robot library for FTC teams, by Kodikas Robotics #24032") : page.lead;
        String other = lang.equals("ro") ? page.url.substring(3) : "ro/" + page.url;
        String data = page.root + page.home + "pages/data.js";
        write(page.url, "<!DOCTYPE html>\n<html lang=" + lang + " data-root=\"" + page.root + "\"><head><meta charset=utf-8><meta name=viewport content=\"width=device-width,initial-scale=1\"><title>" + esc(title) + "</title>"
                + "<meta name=description content=\"" + attr(about) + "\"><meta property=\"og:title\" content=\"" + attr(title) + "\"><meta property=\"og:description\" content=\"" + attr(about) + "\"><meta property=\"og:type\" content=website>"
                + "<link rel=alternate hreflang=" + lang + " href=\"" + HOME + page.url + "\"><link rel=alternate hreflang=" + (lang.equals("ro") ? "en" : "ro") + " href=\"" + HOME + other + "\">"
                + "<script>try{var t=localStorage.getItem('pursuit-theme');if(t)document.documentElement.dataset.theme=t;localStorage.setItem('pursuit-lang','" + lang + "')}catch(e){}</script>"
                + "<link rel=icon href=\"" + page.root + "pages/icon.svg\"><link rel=stylesheet href=\"" + page.root + "pages/site.css\"></head><body class=\"" + kind + "\">"
                + "<a class=skip href=\"#main\">" + t(lang, "Skip to the text") + "</a><header><button id=menu aria-label=\"" + t(lang, "Open the list of pages") + "\" aria-expanded=false><span></span></button>"
                + "<a class=logo href=\"" + page.root + page.home + "index.html\" aria-label=\"" + t(lang, "Pursuit, first page") + "\"><img src=\"" + page.root + "pages/logo.svg\" alt=\"\">" + wordmark() + "</a>"
                + "<button id=find><span>" + t(lang, "Search") + "</span><kbd>Ctrl K</kbd></button><a id=lang href=\"" + page.root + other + "\" " + (lang.equals("ro") ? "lang=en hreflang=en aria-label=\"English\">EN" : "lang=ro hreflang=ro aria-label=\"Română\">RO") + "</a><button id=theme aria-label=\"" + t(lang, "Change between light and dark") + "\"><svg viewBox=\"0 0 24 24\" aria-hidden=true><circle cx=12 cy=12 r=8 /><path d=\"M12 4a8 8 0 0 1 0 16z\"/></svg></button></header>"
                + "<div class=frame><nav id=side aria-label=\"" + t(lang, "All pages") + "\">" + side + "</nav><main id=main>" + (kind.equals("home") ? body : terms(body, page))
                + "<p class=made>Kodikas Pursuit Reimagined, <a href=\"https://kodikas.site/\">Kodikas Robotics #24032</a>. <a href=\"" + page.root + page.home + "pages/about.html\">" + t(lang, "MIT licence") + "</a> · <a href=\"" + CODE + "\">GitHub</a></p></main>"
                + (page.toc.size() > 1 && !kind.equals("home") ? "<aside aria-label=\"" + t(lang, "On this page") + "\"><b>" + t(lang, "On this page") + "</b>" + toc + "</aside>" : "<aside></aside>") + "</div>"
                + "<script src=\"" + data + "\"></script><script src=\"" + page.root + "pages/site.js\"></script></body></html>\n");
    }

    String wordmark() throws Exception { return read(site.resolve("wordmark.html")).replace("\n", ""); }

    void entry(String name, String kind, String url, String text) { entry(name, kind, url, text, ""); }

    void entry(String name, String kind, String url, String text, String code) {
        String t = text.replaceAll("[`*|>#]", " ").replaceAll("\\[([^\\]]+)\\]\\([^)]*\\)", "$1").replaceAll("\\s+", " ").trim();
        StringBuilder into = url.startsWith("ro/") ? indexRo : index;
        into.append(into.length() > 0 ? "," : "").append("[").append(js(name)).append(",").append(js(kind)).append(",").append(js(url)).append(",").append(js(t.length() > 600 ? t.substring(0, 600) : t)).append(code.isEmpty() ? "" : "," + js(code)).append("]");
    }

    void check(String from, String target) {
        String[] p = target.split("#", 2);
        if (!written.contains(p[0])) problems.add(from + " links to the missing page " + p[0]);
        else if (p.length > 1 && !anchors.get(p[0]).contains(p[1])) problems.add(from + " links to the missing part " + target);
    }

    void write(String name, String text) throws Exception {
        Path file = docs.resolve(name);
        Files.createDirectories(file.getParent());
        Files.write(file, text.getBytes(StandardCharsets.UTF_8));
        if (name.endsWith(".html")) written.add(name);
    }

    static String read(Path file) throws Exception { return new String(Files.readAllBytes(file), StandardCharsets.UTF_8).replace("\r", ""); }

    static void clear(Path folder) throws Exception {
        if (!Files.isDirectory(folder)) return;
        try (Stream<Path> all = Files.walk(folder)) { all.sorted(Comparator.reverseOrder()).map(Path::toFile).forEach(File::delete); }
    }

    static String esc(String s) { return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"); }
    static String attr(String s) { return esc(s).replace("\"", "&quot;"); }
    static String strip(String s) { return s.replaceAll("<[^>]+>", "").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&").replace("&nbsp;", " "); }
    static String js(String s) { return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ").replace("<", "\\u003c").replace("\u2028", " ") + "\""; }
}
