import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.Scanner;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * GamechiefAds scaffold: asks the checklist questions (or reads an answers file) and writes the boring parts for you.
 * No install, no libraries, needs only a JDK (any Android developer has one). Run it from your PROJECT ROOT:
 *
 *     java GamechiefAdsInit.java                       (asks questions; saves your answers in gamechiefads-answers.properties)
 *     java GamechiefAdsInit.java --answers gamechiefads-answers.properties --yes     (no questions, e.g. for an AI agent)
 *
 * Options: --app app (the app module folder, default "app"), --package com.your.app (default: read from build.gradle / manifest),
 *          --screens (also copy the starter splash, language and intro screens), --force (overwrite files it made earlier).
 *
 * It writes: AppAdsControllerNew.java (only the ad units you gave), android:name and the AdMob app id in AndroidManifest.xml, the release check
 * (gamechiefads-check.gradle plus one apply line), AGENTS.md (rules for AI agents). It NEVER overwrites a file you changed, and it only
 * prints the dependency lines (the build files differ too much between projects). Placeholders ("later") make the release check stop the build until you
 * put the real ids in.
 */
public class GamechiefAdsInit {
    static final String RAW = "https://raw.githubusercontent.com/gamechiefpk/gamechiefads/main/docs/";
    static final String PLACEHOLDER = "ca-app-pub-XXXXXXXXXXXXXXXX/YYYYYYYYYY";
    static final String PLACEHOLDER_APP = "ca-app-pub-XXXXXXXXXXXXXXXX~YYYYYYYYYY";

    // answer key, question, how many floors a placeholder has ("later" gives that many ids)
    static final String[][] UNITS = {
        {"splashBanner", "Splash banner (1 id, no floors)", "1"},
        {"splashAppOpen", "Splash app open (floors: high, medium, normal)", "3"},
        {"splashInterstitial", "Splash interstitial (floors), needed only if Firebase splashType may be \"interstitial\"", "3"},
        {"banner", "Banner for all screens (floors)", "3"},
        {"exitBanner", "Exit dialog banner (1 id)", "1"},
        {"exitNative", "Exit dialog native experiment (1 id)", "1"},
        {"languageNative", "Language screen native (floors)", "2"},
        {"introNative", "Intro small native (floors)", "3"},
        {"random", "Random interstitial (floors)", "3"},
        {"rewarded", "Rewarded (floors)", "2"},
        {"appOpen", "App open on resume (1 id)", "1"},
        {"splashDouble", "EXTRA: second unit for the double splash ad (blank = same request twice)", "1"},
        {"randomDouble", "EXTRA: second unit for the double random interstitial (blank = same request twice)", "1"},
        {"introSlideNative", "EXTRA: intro full-screen native pages (1 id, no floors)", "1"},
        {"fullScreenNative", "EXTRA: full-screen native popup (1 id)", "1"},
    };
    static final String[][] FLAGS = {
        {"hasLanguage", "Does the app HAVE a language selection screen?"},
        {"hasIntro", "Does the app HAVE intro screens?"},
        {"hasPremium", "Does the app have premium / subscriptions?"},
    };

    static Path root = Paths.get("").toAbsolutePath();
    static Path docsDir;                       // where this script lives (the starter files are next to it)
    static boolean force;
    static final List<String> done = new ArrayList<>();
    static final List<String> todo = new ArrayList<>();

    public static void main(String[] args) throws Exception {
        String app = "app", pkg = null, answersFile = null;
        boolean yes = false, screens = false;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--app": app = args[++i]; break;
                case "--package": pkg = args[++i]; break;
                case "--answers": answersFile = args[++i]; break;
                case "--yes": yes = true; break;
                case "--screens": screens = true; break;
                case "--force": force = true; break;
                default: System.out.println("Unknown option " + args[i]); return;
            }
        }
        docsDir = locateDocs();
        Path appDir = root.resolve(app);
        Path manifest = appDir.resolve("src/main/AndroidManifest.xml");
        if (!Files.exists(manifest)) { System.out.println("No " + manifest + ". Run this from the project root, or pass --app <module folder>."); return; }
        if (pkg == null) pkg = detectPackage(appDir, manifest);

        Properties a = new Properties();
        Path saved = root.resolve(answersFile != null ? answersFile : "gamechiefads-answers.properties");
        if (answersFile != null || (yes && Files.exists(saved))) {
            try (var in = Files.newBufferedReader(saved)) { a.load(in); }
            System.out.println("Answers read from " + saved);
        } else {
            ask(a, pkg);
            try (var out = Files.newBufferedWriter(saved)) { a.store(out, "GamechiefAds answers (run again with --answers " + saved.getFileName() + " --yes)"); }
            done.add("saved your answers: " + root.relativize(saved));
        }
        if (pkg == null || pkg.isBlank()) pkg = a.getProperty("package", "com.yourcompany.yourapp");

        writeAppAdsControllerNew(appDir, pkg, a);
        writeUnitList(appDir, a);
        patchManifest(manifest, a);
        addReleaseCheck(appDir);
        copyAgentRules();
        if (screens) copyScreens(appDir, pkg, a);

        System.out.println("\nDONE:");
        done.forEach(d -> System.out.println("  + " + d));
        printTodo(a);
    }

    // ---- questions

    static void ask(Properties a, String pkg) {
        Scanner in = new Scanner(System.in);
        System.out.println("GamechiefAds setup. Press Enter to skip a question. Type 'later' to leave placeholder ids (the release check stops the build until you replace them).");
        System.out.println("Several ids = floors, separated by commas, the highest paying first.\n");
        a.setProperty("appId", prompt(in, "AdMob app id (ca-app-pub-...~...)"));
        for (String[] u : UNITS) a.setProperty(u[0], prompt(in, u[1]));
        for (String[] f : FLAGS) a.setProperty(f[0], promptYes(in, f[1]) ? "true" : "false");
    }

    static String prompt(Scanner in, String q) {
        System.out.print(q + ": ");
        return in.hasNextLine() ? in.nextLine().trim() : "";
    }

    static boolean promptYes(Scanner in, String q) {
        System.out.print(q + " [y/N]: ");
        return in.hasNextLine() && in.nextLine().trim().toLowerCase().startsWith("y");
    }

    // ---- AppAdsControllerNew.java

    static List<String> ids(Properties a, String key) {
        String v = a.getProperty(key, "").trim();
        if (v.isEmpty()) return List.of();
        if (v.equalsIgnoreCase("later")) {
            int n = 1;
            for (String[] u : UNITS) if (u[0].equals(key)) n = Integer.parseInt(u[2]);
            List<String> r = new ArrayList<>();
            for (int i = 0; i < n; i++) r.add(PLACEHOLDER);
            return r;
        }
        List<String> r = new ArrayList<>();
        for (String s : v.split(",")) if (!s.isBlank()) r.add(s.trim());
        return r;
    }

    static String args(List<String> ids) {
        List<String> q = new ArrayList<>();
        for (String s : ids) q.add("\"" + s + "\"");
        return String.join(", ", q);
    }

    static void writeAppAdsControllerNew(Path appDir, String pkg, Properties a) throws IOException {
        Path dir = appDir.resolve("src/main/java/" + pkg.replace('.', '/'));
        Path file = dir.resolve("AppAdsControllerNew.java");
        if (Files.exists(file) && !force && !read(file).contains("GamechiefAds.init")) {
            todo.add("AppAdsControllerNew.java already exists and is not ours (" + root.relativize(file) + "): add the GamechiefAds.init(...) call from the file gamechiefads-AppAdsControllerNew.java.txt to your Application class.");
            file = root.resolve("gamechiefads-AppAdsControllerNew.java.txt");
        } else if (Files.exists(file) && !force) {
            todo.add("AppAdsControllerNew.java already has GamechiefAds.init: left untouched (use --force to regenerate it).");
            return;
        }
        String appId = a.getProperty("appId", "").trim();
        if (appId.isEmpty() || appId.equalsIgnoreCase("later")) appId = PLACEHOLDER_APP;
        StringBuilder b = new StringBuilder();
        b.append("package ").append(pkg).append(";\n\nimport android.app.Application;\n\nimport com.gcl.gamechiefads.AdsConfig;\nimport com.gcl.gamechiefads.BannerType;\nimport com.gcl.gamechiefads.GamechiefAds;\n\n");
        b.append("/** ALL ad units of the app, in one place (made by GamechiefAdsInit). Debug builds use Google test ads by themselves. */\n");
        b.append("public class AppAdsControllerNew extends Application {\n    @Override\n    public void onCreate() {\n        super.onCreate();\n");
        b.append("        GamechiefAds.init(this, AdsConfig.builder()\n                .appId(\"").append(appId).append("\")\n");
        line(b, a, "splashBanner", "splashBannerUnit", "                // splash: large banner, then app open or interstitial (Firebase splashType). Double is OFF until Firebase turns it on.");
        line(b, a, "splashAppOpen", "splashAppOpenUnits", null);
        line(b, a, "splashInterstitial", "splashInterstitialUnits", null);
        line(b, a, "splashDouble", "splashAppOpenDoubleUnit", null);
        line(b, a, "appOpen", "appOpenUnit", "                // app open when the user comes back (automatic)");
        line(b, a, "languageNative", "languageNativeUnits", "                // natives");
        line(b, a, "introNative", "introNativeUnits", null);
        line(b, a, "introSlideNative", "introSlideNativeUnit", null);
        line(b, a, "fullScreenNative", "fullScreenNativeUnit", null);
        line(b, a, "banner", "bannerUnits", "                // banners: collapsible at the bottom of every normal screen");
        if (!ids(a, "banner").isEmpty()) b.append("                .defaultBannerType(BannerType.COLLAPSIBLE_BOTTOM)\n");
        line(b, a, "exitBanner", "exitBannerUnits", null);
        line(b, a, "random", "randomInterstitialUnits", "                // interstitial: automatic over every 3rd new screen, and on your buttons");
        line(b, a, "randomDouble", "randomInterstitialDoubleUnit", null);
        line(b, a, "rewarded", "rewardedUnits", null);
        if (!ids(a, "exitNative").isEmpty()) b.append("                .nativeAd(\"exit_native\").units(").append(args(ids(a, "exitNative"))).append(")   // exit dialog experiment (Firebase exitDialogAdType = native)\n");
        b.append("                // .autoBanner(true)   a banner at the bottom of EVERY screen, no XML (skip screens: .autoBannerExclude(\"VideoActivity\"))\n");
        b.append("                // .maxAdsPerHour(6).maxAdsPerDay(40)   optional limits for the random interstitial (Firebase maxInterstitialsPerHour/Day change them)\n");
        b.append("                .build());\n");
        if (Boolean.parseBoolean(a.getProperty("hasPremium", "false")))
            b.append("\n        // Premium users see no ads: call it from your billing code\n        // GamechiefAds.setPremium(isPremium);\n");
        b.append("    }\n}\n");
        Files.createDirectories(file.getParent());
        Files.writeString(file, b.toString(), StandardCharsets.UTF_8);
        done.add("wrote " + root.relativize(file));
    }

    /** gamechiefads-units.txt: the ids the release check lets ship (see docs/gamechiefads-check.gradle). Never overwritten unless --force. */
    static void writeUnitList(Path appDir, Properties a) throws IOException {
        Path f = appDir.resolve("gamechiefads-units.txt");
        if (Files.exists(f) && !force) return;
        java.util.LinkedHashSet<String> all = new java.util.LinkedHashSet<>();
        String appId = a.getProperty("appId", "").trim();
        if (!appId.isEmpty() && !appId.equalsIgnoreCase("later")) all.add(appId);
        for (String[] u : UNITS) all.addAll(ids(a, u[0]));
        all.removeIf(i -> i.contains("XXXX") || i.contains("YOUR"));
        if (all.isEmpty()) return;
        Files.writeString(f, "# Every AdMob id this app may ship. ./gradlew assembleRelease stops when the code uses an id that is not here (a typo, or an id of another app).\n"
            + String.join("\n", all) + "\n", StandardCharsets.UTF_8);
        done.add("wrote " + root.relativize(f) + " (the ids the release check allows)");
    }

    static void line(StringBuilder b, Properties a, String key, String method, String comment) {
        List<String> ids = ids(a, key);
        if (ids.isEmpty()) return;
        if (comment != null) b.append("\n").append(comment).append("\n");
        b.append("                .").append(method).append("(").append(args(ids)).append(")\n");
    }

    // ---- manifest, build files, agent rules, screens

    static void patchManifest(Path manifest, Properties a) throws IOException {
        String m = read(manifest), orig = m;
        Matcher app = Pattern.compile("<application\\b[^>]*>").matcher(m);
        if (!app.find()) { todo.add("AndroidManifest.xml has no <application> tag: add android:name=\".AppAdsControllerNew\" and the AdMob app id meta-data yourself."); return; }
        String tag = app.group();
        if (!tag.contains("android:name=")) {
            m = m.replace(tag, tag.replaceFirst("<application", "<application\n        android:name=\".AppAdsControllerNew\""));
        } else if (!tag.contains(".AppAdsControllerNew")) {
            todo.add("<application> already has an android:name (your own Application class): call GamechiefAds.init(...) from its onCreate (see gamechiefads-AppAdsControllerNew.java.txt or AppAdsControllerNew.java).");
        }
        if (!m.contains("com.google.android.gms.ads.APPLICATION_ID")) {
            String id = a.getProperty("appId", "").trim();
            if (id.isEmpty() || id.equalsIgnoreCase("later")) id = PLACEHOLDER_APP;
            m = m.replaceFirst("</application>", "    <meta-data\n            android:name=\"com.google.android.gms.ads.APPLICATION_ID\"\n            android:value=\"" + id + "\" />\n    </application>");
        }
        if (!m.equals(orig)) { Files.writeString(manifest, m, StandardCharsets.UTF_8); done.add("patched " + root.relativize(manifest) + " (android:name, AdMob app id)"); }
    }

    static void addReleaseCheck(Path appDir) throws IOException {
        Path gradle = Files.exists(appDir.resolve("build.gradle.kts")) ? appDir.resolve("build.gradle.kts") : appDir.resolve("build.gradle");
        if (!Files.exists(gradle)) { todo.add("No build.gradle found in " + appDir + ": copy docs/gamechiefads-check.gradle yourself and apply it."); return; }
        Path check = appDir.resolve("gamechiefads-check.gradle");
        if (!Files.exists(check) || force) { Files.writeString(check, fetch("gamechiefads-check.gradle"), StandardCharsets.UTF_8); done.add("wrote " + root.relativize(check) + " (release check)"); }
        String g = read(gradle);
        if (!g.contains("gamechiefads-check.gradle")) {
            boolean kts = gradle.getFileName().toString().endsWith(".kts");
            Files.writeString(gradle, g + (g.endsWith("\n") ? "" : "\n") + "\n// GamechiefAds release check: stops a release build with test ads, placeholder ids or the old ads library\n"
                + (kts ? "apply(from = \"gamechiefads-check.gradle\")\n" : "apply from: \"gamechiefads-check.gradle\"\n"), StandardCharsets.UTF_8);
            done.add("added the apply line to " + root.relativize(gradle));
        }
    }

    static void copyAgentRules() throws IOException {
        Path f = root.resolve("AGENTS.md");
        if (Files.exists(f) && !force) { todo.add("AGENTS.md exists: add the lines of docs/starter/AGENT_RULES.md to it so AI agents follow the ads guide."); return; }
        Files.writeString(f, fetch("starter/AGENT_RULES.md"), StandardCharsets.UTF_8);
        done.add("wrote AGENTS.md (rules for AI agents; copy it to GEMINI.md for Gemini)");
    }

    static void copyScreens(Path appDir, String pkg, Properties a) throws IOException {
        List<String> java = new ArrayList<>(List.of("SplashActivity"));
        List<String> layouts = new ArrayList<>(List.of("activity_splash"));
        if (Boolean.parseBoolean(a.getProperty("hasLanguage", "false"))) { java.add("LanguageActivity"); layouts.add("activity_language"); }
        java.add("IntroActivity");
        layouts.addAll(List.of("activity_intro", "intro_page_1", "intro_page_2", "intro_page_3"));
        if (!Boolean.parseBoolean(a.getProperty("hasIntro", "false"))) todo.add("The app has no intro screens: the intro is compulsory, so IntroActivity and its layouts were added. Put your own slide content in intro_page_*.xml.");
        Path jdir = appDir.resolve("src/main/java/" + pkg.replace('.', '/'));
        for (String n : java) {
            Path f = jdir.resolve(n + ".java");
            if (Files.exists(f) && !force) { todo.add(n + ".java exists: left untouched."); continue; }
            Files.createDirectories(f.getParent());
            Files.writeString(f, fetch("starter/" + n + ".java").replace("com.yourcompany.yourapp", pkg), StandardCharsets.UTF_8);
            done.add("wrote " + root.relativize(f));
        }
        Path ldir = appDir.resolve("src/main/res/layout");
        for (String n : layouts) {
            Path f = ldir.resolve(n + ".xml");
            if (Files.exists(f) && !force) { todo.add("layout " + n + ".xml exists: left untouched."); continue; }
            Files.createDirectories(ldir);
            Files.writeString(f, fetch("starter/res/layout/" + n + ".xml"), StandardCharsets.UTF_8);
            done.add("wrote " + root.relativize(f));
        }
        todo.add("Register the screens in AndroidManifest.xml (see docs/starter/AndroidManifest.snippet.xml): SplashActivity as the launcher" + (java.contains("LanguageActivity") ? ", LanguageActivity" : "") + ", IntroActivity.");
        todo.add("Check the next-screen order in the copied files: Splash -> Language (if any) -> Intro -> your home screen (the starters point at HomeActivity).");
    }

    // ---- what is left for you

    static void printTodo(Properties a) {
        System.out.println("\nSTILL TO DO (by you):");
        System.out.println("  1. Dependencies (build files differ, so they are not edited). In settings.gradle(.kts) add the JitPack repository, in app/build.gradle:");
        System.out.println("       implementation(\"com.github.gamechiefpk.gamechiefads:gamechiefads:LATEST_TAG\")   // see the README for the tag");
        System.out.println("       configurations.all { exclude(group = \"com.google.android.gms\", module = \"play-services-ads\"); exclude(group = \"com.google.android.gms\", module = \"play-services-ads-lite\") }");
        int n = 2;
        for (String t : todo) System.out.println("  " + (n++) + ". " + t);
        boolean placeholders = a.stringPropertyNames().stream().anyMatch(k -> "later".equalsIgnoreCase(a.getProperty(k).trim()));
        if (placeholders || a.getProperty("appId", "").isBlank())
            System.out.println("  " + (n++) + ". Replace the placeholder ids (XXXX) in AppAdsControllerNew.java and AndroidManifest.xml with your real AdMob ids. ./gradlew assembleRelease stops until you do.");
        System.out.println("  " + (n++) + ". Firebase: upload docs/firebase/remoteconfig.template.json (firebase deploy --only remoteconfig) and check it with ./gradlew gamechiefAdsValidateRules.");
        System.out.println("  " + (n) + ". Run a debug build and read logcat (tag GamechiefAds): it prints a setup check in plain words. Then ./gradlew assembleRelease.");
        System.out.println("\nThen follow the guide for each screen: adsIntegrationSkills.md (https://github.com/gamechiefpk/gamechiefads).");
    }

    // ---- helpers

    static String detectPackage(Path appDir, Path manifest) throws IOException {
        for (String g : new String[]{"build.gradle.kts", "build.gradle"}) {
            Path f = appDir.resolve(g);
            if (Files.exists(f)) {
                Matcher m = Pattern.compile("(?:namespace|applicationId)\\s*(?:=|\\s)\\s*[\"']([\\w.]+)[\"']").matcher(read(f));
                if (m.find()) return m.group(1);
            }
        }
        Matcher m = Pattern.compile("package=\"([\\w.]+)\"").matcher(read(manifest));
        return m.find() ? m.group(1) : null;
    }

    static String read(Path p) throws IOException { return Files.readString(p, StandardCharsets.UTF_8); }

    /** The docs folder of the library when the script runs from a checkout, else null (files are then fetched from GitHub). */
    static Path locateDocs() {
        String src = System.getProperty("sun.java.command", "");
        for (String part : src.split(" ")) {
            if (part.endsWith("GamechiefAdsInit.java")) {
                Path p = Paths.get(part).toAbsolutePath().getParent();
                if (p != null && Files.exists(p.resolve("starter"))) return p;
            }
        }
        return null;
    }

    static String fetch(String rel) throws IOException {
        if (docsDir != null && Files.exists(docsDir.resolve(rel))) return read(docsDir.resolve(rel));
        try {
            HttpResponse<String> r = HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create(RAW + rel)).build(), HttpResponse.BodyHandlers.ofString());
            if (r.statusCode() != 200) throw new IOException("HTTP " + r.statusCode());
            return r.body();
        } catch (InterruptedException | IOException e) {
            throw new IOException("Could not get " + rel + " (not next to this script, and not downloadable from " + RAW + rel + "): " + e.getMessage());
        }
    }
}
