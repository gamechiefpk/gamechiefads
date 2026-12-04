// GamechiefAdsAudit: READ-ONLY scan of an Android project for an OLD ads integration (Phase 1 of adsIntegrationSkills.md).
//
// Run it from anywhere (JDK 11+, no libraries, changes nothing but the report file):
//     java docs/GamechiefAdsAudit.java /path/to/old/app          (the folder is optional, default = current folder)
// It writes  gamechiefads-audit.md  into that folder and prints the same table:
//     file | line | what it is | action (remove / replace / keep), the old ad unit ids (ca-app-pub-...), and the screens that show ads.
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.*;

public class GamechiefAdsAudit {
    record Rule(String kind, Pattern pattern, String what, String action) { }
    record Hit(String file, int line, String what, String action, String text) { }

    static Rule r(String kind, String regex, String what, String action) {
        return new Rule(kind, Pattern.compile(regex), what, action);
    }

    static final List<Rule> GRADLE = List.of(
            r("gradle", "play-services-ads(-lite)?\\b|firebase-ads", "old Google ads SDK", "remove (the Next-Gen SDK comes with the library)"),
            r("gradle", "user-messaging-platform|com\\.google\\.android\\.ump", "old consent library", "remove (the library has consent)"),
            r("gradle", "com\\.google\\.ads\\.mediation|unity3d\\.ads|applovin|audience-network|com\\.facebook\\.android:audience|pangle|bytedance|mbridge|mintegral|ironsource|vungle|chartboost|inmobi|startapp|adcolony|pubnative|fyber|digitalturbine|moloco|liftoff",
                    "mediation adapter / other ad network", "remove (ask the developer if mediation must stay)"),
            r("gradle", "shimmer|lottie", "shimmer / lottie (maybe only for ad placeholders)", "check: remove if only ads use it"),
            r("gradle", "exclude\\s+group:\\s*['\"]com\\.google\\.android\\.gms['\"]", "exclude of gms", "check: the Next-Gen setup needs its own exclude"),
            r("gradle", "maven\\s*\\{?\\s*url|url\\s*[= (]['\"]https?://[^'\"]*(pangle|mintegral|unity|applovin|ironsource|vungle|inmobi|bytedance|chartboost|fyber)",
                    "maven repository of an ad network", "remove if only ad SDKs needed it"),
            r("gradle", "enableJetifier", "jetifier flag", "check: remove if only ads needed it"),
            r("gradle", "^(?!.*(implementation|api|classpath|compileOnly|exclude)).*(?i)(admob|ads|applovin|unity|ironsource|pangle|mintegral|vungle)[A-Za-z_.]*\\s*(=|:)\\s*['\"]?[0-9]+\\.[0-9]+", "ads version variable", "remove"));

    static final List<Rule> MANIFEST = List.of(
            r("manifest", "com\\.google\\.android\\.gms\\.ads\\.APPLICATION_ID", "AdMob app id", "KEEP (UMP still needs it)"),
            r("manifest", "AD_MANAGER_APP|DELAY_APP_MEASUREMENT_INIT|OPTIMIZE_INITIALIZATION|OPTIMIZE_AD_LOADING", "old ads flags", "remove"),
            r("manifest", "com\\.google\\.android\\.gms\\.ads\\.AdActivity|AppLovinSdkKey|applovin\\.sdk\\.key|com\\.applovin|com\\.unity3d|com\\.ironsource|com\\.vungle|com\\.mbridge|com\\.bytedance|com\\.facebook\\.ads",
                    "ad network component", "remove"),
            r("manifest", "<queries>", "queries block (maybe for ad apps)", "check"));

    static final List<Rule> CODE = List.of(
            r("code", "\\bMobileAds\\b|com\\.google\\.android\\.gms\\.ads|\\bUnityAds\\b|\\bIronSource\\b|\\bAppLovin[A-Za-z]*\\b", "old ads SDK call", "replace with GamechiefAds"),
            r("code", "\\b(InterstitialAd|AppOpenAd|RewardedAd|RewardedInterstitialAd|AdView|AdRequest|AdLoader|NativeAdView|UnifiedNativeAd|AdListener|FullScreenContentCallback|AdManagerAdView)\\b",
                    "ad class in a screen", "replace with GamechiefAds.load...Ad"),
            r("code", "\\bUserMessagingPlatform\\b|\\bConsentInformation\\b|\\bConsentForm\\b", "old consent code", "remove (the library has consent)"),
            r("code", "\\bProcessLifecycleOwner\\b|@OnLifecycleEvent", "process lifecycle (maybe app-open)", "check: the library has app-open"),
            r("code", "\\bcom\\.google\\.android\\.libraries\\.ads\\.mobile\\.sdk\\b", "Next-Gen SDK call", "move behind GamechiefAds"));

    static final List<Rule> RES = List.of(
            r("res", "com\\.google\\.android\\.gms\\.ads\\.(AdView|nativead)|NativeAdView|AdManagerAdView", "ad view in a layout", "replace with a FrameLayout + tag gads_banner"),
            r("res", "(?i)shimmer", "shimmer in a layout", "remove (the library has its own shimmer)"),
            r("res", "(?i)lottie", "lottie view", "check: remove if only a loader"));

    static final List<Rule> PROGUARD = List.of(
            r("proguard", "com\\.google\\.android\\.gms\\.ads|-dontwarn\\s+com\\.(applovin|unity3d|ironsource|vungle|mbridge|bytedance|facebook\\.ads)", "old ads rule", "remove"));

    static final Pattern UNIT = Pattern.compile("ca-app-pub-\\d{10,}[~/]\\d{5,}");
    static final Pattern CLASS_NAME = Pattern.compile("(?i)(ad|ads|admob|consent|appopen)[A-Za-z]*(manager|controller|helper|util|utils|handler)|(manager|controller|helper)[A-Za-z]*ads?\\b");
    static final Set<String> SKIP_DIRS = Set.of("build", ".git", ".gradle", ".idea", "node_modules", "out");

    public static void main(String[] args) throws IOException {
        Path root = Paths.get(args.length > 0 ? args[0] : ".").toAbsolutePath().normalize();
        if (!Files.isDirectory(root)) { System.err.println("Not a folder: " + root); System.exit(2); }
        List<Path> files;
        try (Stream<Path> s = Files.walk(root)) {
            files = s.filter(Files::isRegularFile).filter(p -> !skipped(root, p)).collect(Collectors.toList());
        }
        List<Hit> hits = new ArrayList<>();
        Map<String, Set<String>> units = new TreeMap<>();
        Map<String, Set<String>> screens = new TreeMap<>();
        Map<String, String> codeText = new TreeMap<>();      // code file -> text (second pass: who uses the old ads helper classes)
        Set<String> helpers = new TreeSet<>();               // simple names of the old ads helper classes
        Set<String> activities = new TreeSet<>();            // every <activity> of the manifests
        for (Path f : files) {
            String rel = root.relativize(f).toString().replace('\\', '/');
            List<Rule> rules = rulesFor(f, rel);
            boolean isCode = rel.endsWith(".java") || rel.endsWith(".kt");
            boolean isText = rules != null || rel.endsWith(".xml") || rel.endsWith(".json") || rel.endsWith(".properties") || rel.endsWith(".toml");
            if (!isText && !isCode) continue;
            List<String> lines;
            try { lines = Files.readAllLines(f, StandardCharsets.UTF_8); } catch (IOException | RuntimeException e) { continue; }
            if (isCode && CLASS_NAME.matcher(f.getFileName().toString()).find())
                hits.add(new Hit(rel, 1, "file name looks like an old ads controller", "replace (read it first, then remove)", f.getFileName().toString()));
            boolean showsAd = false;
            String joined = String.join("\n", lines);
            if (isCode) codeText.put(rel, joined);
            if (f.getFileName().toString().equals("AndroidManifest.xml")) {
                Matcher am = Pattern.compile("<activity[^>]*?android:name\\s*=\\s*\"([^\"]+)\"").matcher(joined);
                while (am.find()) activities.add(am.group(1));
            }
            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i);
                Matcher um = UNIT.matcher(line);
                while (um.find()) units.computeIfAbsent(um.group(), k -> new TreeSet<>()).add(rel + ":" + (i + 1));
                if (rules == null) continue;
                String trimmed = line.trim();
                if (trimmed.contains("com.github.gamechiefpk") || trimmed.contains("gamechiefads-check")) continue;
                if (trimmed.startsWith("exclude") && trimmed.contains("play-services-ads")) continue;      // the exclude the new library needs
                if (trimmed.contains("play-services-ads-identifier")) continue;
                if (trimmed.startsWith("//") || trimmed.startsWith("*") || trimmed.startsWith("/*")) continue;
                for (Rule rule : rules) {
                    if (trimmed.startsWith("import ") && rule.what.equals("ad class in a screen")) continue;      // one row per use, not per import
                    if (rule.pattern.matcher(line).find()) {
                        hits.add(new Hit(rel, i + 1, rule.what, rule.action, trimmed));
                        if (rule.kind.equals("code") && rule.what.equals("ad class in a screen")) showsAd = true;
                        if (rule.kind.equals("res") && rule.what.equals("ad view in a layout")) showsAd = true;
                    }
                }
            }
            String cls = f.getFileName().toString().replaceAll("\\.(java|kt)$", "");
            if (showsAd) {
                screens.computeIfAbsent(rel, k -> new TreeSet<>()).add("shows or loads an ad");
                boolean isScreen = isCode && joined.matches("(?s).*\\b(extends|:)\\s*(AppCompatActivity|Activity|FragmentActivity|ComponentActivity|Fragment|DialogFragment|Application)\\b.*");
                if (isCode && !isScreen) helpers.add(cls);
            }
            if (isCode && CLASS_NAME.matcher(f.getFileName().toString()).find()) helpers.add(cls);
        }
        // second pass: a screen that calls an old ads helper class (AdsController.loadBanner(...)) shows ads through it
        for (String helper : helpers) {
            Pattern use = Pattern.compile("\\b" + Pattern.quote(helper) + "\\b");
            codeText.forEach((file, text) -> {
                if (file.endsWith("/" + helper + ".java") || file.endsWith("/" + helper + ".kt")) return;
                if (use.matcher(text).find()) screens.computeIfAbsent(file, k -> new TreeSet<>()).add("uses the old ads helper " + helper);
            });
        }
        String report = render(root, hits, units, screens, activities);
        Path out = root.resolve("build").resolve("gamechiefads-audit.md");      // build/ is git-ignored: the project stays clean
        Files.createDirectories(out.getParent());
        Files.writeString(out, report, StandardCharsets.UTF_8);
        System.out.println(report);
        System.out.println("Report written to " + out);
    }

    static boolean skipped(Path root, Path p) {
        for (Path part : root.relativize(p)) if (SKIP_DIRS.contains(part.toString())) return true;
        String n = p.getFileName().toString();
        String low = rel(root, p);
        if (low.startsWith("build/") || n.startsWith("gamechiefads-") || n.equals("AGENTS.md") || n.equals("GEMINI.md") || n.equals("remoteconfig.template.json") || n.startsWith("GamechiefAds")) return true;
        return n.equals("gamechiefads-audit.md") || n.endsWith(".png") || n.endsWith(".jpg") || n.endsWith(".jar") || n.endsWith(".aar") || n.endsWith(".so") || n.endsWith(".webp");
    }

    static String rel(Path root, Path p) { return root.relativize(p).toString().replace('\\', '/'); }

    static List<Rule> rulesFor(Path f, String rel) {
        String n = f.getFileName().toString();
        if (n.endsWith(".gradle") || n.endsWith(".gradle.kts") || n.equals("gradle.properties") || n.equals("libs.versions.toml")) return GRADLE;
        if (n.equals("AndroidManifest.xml")) return MANIFEST;
        if (n.endsWith(".java") || n.endsWith(".kt")) return CODE;
        if (rel.contains("/res/") && n.endsWith(".xml")) return RES;
        if (n.contains("proguard") || n.equals("consumer-rules.pro")) return PROGUARD;
        return null;
    }

    static String esc(String s) { return s.replace("|", "\\|").replace("`", "'"); }

    static String render(Path root, List<Hit> hits, Map<String, Set<String>> units, Map<String, Set<String>> screens, Set<String> activities) {
        StringBuilder sb = new StringBuilder();
        sb.append("# GamechiefAds audit\n\nProject: `").append(root).append("`\n\n");
        sb.append("## Summary\n\n- ").append(hits.size()).append(" places to look at in ").append(hits.stream().map(Hit::file).distinct().count()).append(" files\n");
        sb.append("- ").append(units.size()).append(" old ad unit id(s)\n- ").append(screens.size()).append(" screen(s)/layout(s) that show ads\n\n");
        if (hits.isEmpty() && units.isEmpty()) { sb.append("Nothing old found: go straight to Step 0.\n"); return sb.toString(); }
        sb.append("## Table (file, line, what, action)\n\n| File | Line | What it is | Action | Text |\n|---|---|---|---|---|\n");
        for (Hit h : hits) {
            String t = h.text.length() > 90 ? h.text.substring(0, 90) + "..." : h.text;
            sb.append("| ").append(esc(h.file)).append(" | ").append(h.line).append(" | ").append(h.what).append(" | ").append(h.action).append(" | `").append(esc(t)).append("` |\n");
        }
        sb.append("\n## Old ad unit ids (likely answers for Step 0 section A)\n\n");
        if (units.isEmpty()) sb.append("none found\n");
        units.forEach((id, where) -> sb.append("- `").append(id).append("`  (").append(String.join(", ", where)).append(")\n"));
        sb.append("\n## Screens that show ads (places to migrate in Phase 4)\n\n");
        if (screens.isEmpty()) sb.append("none found\n");
        screens.forEach((sc, why) -> sb.append("- ").append(sc).append("  (").append(String.join("; ", why)).append(")\n"));
        sb.append("\n## Every screen (Activity) of the manifest: give EACH one an ad decision in Phase 4\n\n");
        if (activities.isEmpty()) sb.append("none found\n");
        activities.forEach(a -> sb.append("- ").append(a).append("\n"));
        sb.append("\nThe list is not complete for Fragments and dialogs: also check them by reading the code (language, intro, home, exit dialog, settings, locked-feature dialogs).\n");
        sb.append("\nNext: show this to the developer and ask \"Remove all of this and move to GamechiefAds?\" (Phase 1 of adsIntegrationSkills.md). A re-run after the cleanup should list only the AdMob app id.\n");
        return sb.toString();
    }
}
