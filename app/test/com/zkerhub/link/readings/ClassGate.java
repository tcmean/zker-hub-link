package com.zkerhub.link.readings;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * The build's class-file gate (DECISIONS S29, S31). Reads compiled .class files, not source, so respelling the source
 * (escapes, spacing, method references) cannot get past it. Every class must be in an allowed package; every class in
 * com.zkerhub.link.app may refer only to what the allowlist names; readings classes may not reach the network beyond
 * reading local interface addresses. Depends on the JDK only, so build.sh can run it before the tests (and with
 * --skip-tests). Usage: {@code java ClassGate <classes dir> <app allowlist> <probe allowlist> <qr allowlist> <src dir> [library jar...]};
 * exit 1 on a breach. DECISIONS S43: the vendored io.nayuki.qrcodegen classes get a baseline of their own (qr-allowlist.txt) and the never-list. DECISIONS S37 adds the forged-name checks and the probe baseline (everything the probe refers to
 * outside itself is listed in probe-allowlist.txt, which the build reads and never writes). The library jars (android.jar) are read to resolve inherited calls; the running JDK is always searched too.
 */
public final class ClassGate {
    static final String APP = "com/zkerhub/link/app/";
    static final String PROBE = "com/zkerhub/link/readings/";
    static final String QR = "io/nayuki/qrcodegen/";
    static final String NET_CLASS = APP + "TomTomClient";
    static final String GITHUB_CLASS = APP + "GitHubClient";
    static final String APK_PROVIDER_CLASS = APP + "ApkFileProvider";
    static final String SERVICE_CLASS = APP + "DriveService";
    static final String CHARGE_CLASS = APP + "ChargeService";
    static final String KEYS_CLASS = APP + "AppKeys";
    static final String REFLECT_CLASS = PROBE + "ReflectGate";
    static final String GETPROP_CLASS = PROBE + "Getprop";
    static final String RAWFORM_CLASS = PROBE + "RawForm";
    private static final String METAFACTORY_OWNER = "java/lang/invoke/LambdaMetafactory";
    private static final String METAFACTORY_NAME = "metafactory";
    private static final String LOOKUP = "java/lang/invoke/MethodHandles$Lookup";
    private static final String METAFACTORY_DESC = "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;"
            + "Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodHandle;"
            + "Ljava/lang/invoke/MethodType;)Ljava/lang/invoke/CallSite;";
    private static final Pattern DESC_CLASS = Pattern.compile("L([^;]+);");
    private static final String UNRESOLVED = "?";

    /** Never allowed to the app part, whatever the allowlist says. A trailing slash is a package prefix. */
    private static final String[] DENY_PREFIX = {
            "java/lang/reflect/", "java/lang/invoke/", "java/lang/ClassLoader", "java/lang/Runtime", "java/lang/Process",
            "java/lang/ProcessBuilder", "java/net/URLClassLoader", "java/security/SecureClassLoader",
            "java/lang/System#load", "java/lang/System#loadLibrary", "android/hardware/Camera", "android/hardware/camera2/",
            "android/app/AlarmManager", "android/app/job/", "android/app/DownloadManager",
            "android/webkit/", "dalvik/system/"};
    private static final Set<String> CONTENT_DENIED = new HashSet<>(Arrays.asList("insert", "update", "delete", "call", "bulkInsert", "applyBatch", "openOutputStream"));
    private static final String[] DENY_MEMBER = {"openCamera", "newWakeLock", "loadLibrary", "createCaptureSession",
            "setKeepScreenOn", "FLAG_KEEP_SCREEN_ON"};
    private static final String[] NET_PREFIX = {"java/net/", "javax/net/", "android/net/"};

    /** Probe (readings) classes: never these, so INTERNET in the manifest cannot be used from the probe. */
    private static final String[] PROBE_NET_DENY = {"java/net/", "javax/net/", "android/net/http/", "android/webkit/WebView",
            "android/app/DownloadManager"};
    /** The only java.net the probe uses (Probes.java reads local interface addresses). No DNS lookups, ever. */
    private static final Set<String> PROBE_NET_CLASSES = new HashSet<>(Arrays.asList(
            "java/net/InetAddress", "java/net/Inet4Address", "java/net/NetworkInterface"));
    private static final Set<String> PROBE_NET_MEMBERS = new HashSet<>(Arrays.asList(
            "java/net/InetAddress#getHostAddress", "java/net/InetAddress#isLinkLocalAddress",
            "java/net/InetAddress#isLoopbackAddress", "java/net/InetAddress#isSiteLocalAddress",
            "java/net/NetworkInterface#getName", "java/net/NetworkInterface#getNetworkInterfaces",
            "java/net/NetworkInterface#isLoopback", "java/net/NetworkInterface#isUp", "java/net/NetworkInterface#isVirtual"));

    /**
     * DECISIONS S44/S45. Never in any probe class, ReflectGate and Getprop included: constructing or opening anything by name,
     * loading classes, method handles, deserialization, a Runtime, the vendor class loaders. (Proxies: ReflectGate only, PA3 OP1.)
     */
    private static final String[] PROBE_NEVER_CLASS = {"java/lang/invoke/", "java/lang/reflect/Constructor",
            "java/lang/reflect/AccessibleObject", "java/lang/Runtime", "java/util/ServiceLoader", "java/io/ObjectInput",
            "java/io/ObjectInputStream", "java/io/ObjectStreamClass", "android/os/Parcel", "android/system/"};
    private static final Set<String> PROBE_NEVER_MEMBER = new HashSet<>(Arrays.asList("setAccessible", "newInstance",
            "getConstructor", "getConstructors", "getDeclaredConstructor", "getDeclaredConstructors", "loadClass", "loadDex",
            "defineClass", "readObject", "readValue", "readSerializable", "readParcelable", "setClassLoader"));
    /** Reflection types: only ReflectGate (checked by class name and SourceFile) may refer to them. */
    private static final String[] REFLECT_ONLY_CLASS = {"java/lang/ClassLoader", "java/lang/reflect/Method", "java/lang/reflect/Field",
            "java/lang/reflect/InvocationTargetException", "java/lang/reflect/Modifier", "java/lang/reflect/Proxy",
            "java/lang/reflect/InvocationHandler"};
    /** Digests: only RawForm (PA3), which hashes the bytes of a capture with a salt that is never written. */
    private static final String[] DIGEST_ONLY_CLASS = {"java/security/MessageDigest"};
    /** The only java.lang.Class methods other probe classes may call; every other one is for ReflectGate. */
    private static final Set<String> PROBE_CLASS_SAFE = new HashSet<>(Arrays.asList("getName", "getSimpleName", "isArray",
            "isInterface", "getComponentType", "desiredAssertionStatus", "hashCode", "equals", "toString"));
    /** Shell types: only Getprop. */
    private static final String[] SHELL_ONLY_CLASS = {"java/lang/Process", "java/lang/ProcessBuilder"};
    /** Source files that exist once: the file name and the folder where it may live (S37, S45). */
    private static final String[][] ONE_FILE = {{"TomTomClient.java", APP}, {"GitHubClient.java", APP},
            {"ApkFileProvider.java", APP}, {"DriveService.java", APP}, {"ChargeService.java", APP},
            {"ReflectGate.java", PROBE}, {"Getprop.java", PROBE}, {"RawForm.java", PROBE}};

    /** Class names (slashes) and member entries ("owner#name") from the allowlist file. */
    static final class Allowlist {
        final Set<String> classes = new HashSet<>();
        final Set<String> members = new HashSet<>();
        final Set<String> classesWithMembers = new HashSet<>();
        /** Entries with a descriptor, "owner#name(args)ret": exactly that overload, not the name (DECISIONS S59). */
        final Set<String> signatures = new HashSet<>();

        static Allowlist parse(List<String> lines) {
            Allowlist a = new Allowlist();
            for (String raw : lines) {
                String line = raw.replaceAll("#\\s.*$|^#.*$", "").trim();
                if (line.isEmpty()) {
                    continue;
                }
                if (line.endsWith("/") || line.contains("*")) {
                    throw new IllegalArgumentException("allowlist has no package or wildcard entries: " + line);
                }
                int hash = line.indexOf('#');
                if (hash < 0) {
                    a.classes.add(line);
                } else if (line.indexOf('(') > hash) {
                    a.signatures.add(line);
                    a.classesWithMembers.add(line.substring(0, hash));
                } else {
                    a.members.add(line);
                    a.classesWithMembers.add(line.substring(0, hash));
                }
            }
            return a;
        }

        static Allowlist read(Path file) throws IOException {
            return parse(Files.readAllLines(file, StandardCharsets.UTF_8));
        }
    }

    /** One parsed class file: constant pool, shape, source file, and which constants are invoked by real call instructions. */
    static final class Parsed {
        int n;
        int[] tag;
        int[] a;
        int[] b;
        String[] utf;
        String self;
        String superName;
        String source;
        /** EnclosingMethod's class and NestHost, when present (null otherwise). */
        String enclosing;
        String nestHost;
        /** InnerClasses entries as {inner, outer or null}. */
        final List<String[]> innerClasses = new ArrayList<>();
        final List<String> interfaces = new ArrayList<>();
        /** Every int constant in the constant pool (DECISIONS S50, for ProbeTests' colour check on compiled classes). */
        final List<Integer> ints = new ArrayList<>();
        /** Float, long and double constants of the pool, and the operands of bipush and sipush in the code (DECISIONS S55). */
        final List<Float> floats = new ArrayList<>();
        final List<Long> longs = new ArrayList<>();
        final List<Double> doubles = new ArrayList<>();
        final List<Integer> codeInts = new ArrayList<>();
        /** "name:descriptor" of every field and method this class declares. */
        final Set<String> members = new HashSet<>();
        final List<String> memberDescs = new ArrayList<>();
        final Map<Integer, int[]> bootstraps = new HashMap<>();
        /** Constant pool indexes used as the operand of invokevirtual/special/static/interface. */
        final Set<Integer> called = new HashSet<>();
        /** Pool indexes of the methods invoked with invokestatic, and of the classes an instruction names (new, checkcast, ldc and the like). */
        final Set<Integer> staticCalled = new HashSet<>();
        final Set<Integer> classUsed = new HashSet<>();
    }

    /** The app's own classes plus the library classes (jars, then the running JDK), to resolve inherited members. */
    static final class Hierarchy {
        private final Map<String, Parsed> app = new HashMap<>();
        private final Map<String, Parsed> outside = new HashMap<>();
        private final List<ZipFile> jars = new ArrayList<>();

        static Hierarchy of(List<Path> classFiles, List<Path> libraryJars) throws IOException {
            Hierarchy h = new Hierarchy();
            for (Path f : classFiles) {
                Parsed p = parse(Files.readAllBytes(f));
                h.app.put(p.self, p);
            }
            for (Path j : libraryJars) {
                h.jars.add(new ZipFile(j.toFile()));
            }
            return h;
        }

        /** A class of the build being checked (never a library class), or null. */
        Parsed appClass(String cls) {
            return app.get(cls);
        }

        Parsed find(String cls) {
            Parsed p = app.get(cls);
            if (p != null || outside.containsKey(cls)) {
                return p != null ? p : outside.get(cls);
            }
            p = null;
            try {
                byte[] bytes = null;
                for (ZipFile z : jars) {
                    ZipEntry e = z.getEntry(cls + ".class");
                    if (e != null) {
                        try (InputStream is = z.getInputStream(e)) {
                            bytes = readAll(is);
                        }
                        break;
                    }
                }
                if (bytes == null) {
                    try (InputStream is = ClassLoader.getSystemResourceAsStream(cls + ".class")) {
                        bytes = is == null ? null : readAll(is);
                    }
                }
                p = bytes == null ? null : parse(bytes);
            } catch (IOException e) {
                p = null;
            }
            outside.put(cls, p);
            return p;
        }

        /**
         * The class that declares the member, found by walking the superclass and interface chain from {@code cls}.
         * UNRESOLVED when a class on the way cannot be read, so an unknown chain fails the gate rather than passing.
         */
        String declaring(String cls, String name, String desc, Set<String> seen) {
            if (!seen.add(cls)) {
                return null;
            }
            Parsed p = find(cls);
            if (p == null) {
                return UNRESOLVED;
            }
            if (p.members.contains(name + ":" + desc)) {
                return cls;
            }
            boolean unknown = false;
            List<String> up = new ArrayList<>();
            if (p.superName != null) {
                up.add(p.superName);
            }
            up.addAll(p.interfaces);
            for (String s : up) {
                String d = declaring(s, name, desc, seen);
                if (d == null) {
                    continue;
                }
                if (d.equals(UNRESOLVED)) {
                    unknown = true;
                } else {
                    return d;
                }
            }
            return unknown ? UNRESOLVED : null;
        }
    }

    private static byte[] readAll(InputStream is) throws IOException {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int r;
        while ((r = is.read(buf)) > 0) {
            out.write(buf, 0, r);
        }
        return out.toByteArray();
    }

    /**
     * Check mode: {@code <classes dir> <app allowlist> <probe allowlist> <qr allowlist> <src dir> [library jar...]}.
     * Baseline mode (run by hand, never by the build): {@code --write-probe-baseline|--write-qr-baseline <classes dir> <out file> [library jar...]}.
     */
    public static void main(String[] args) throws IOException {
        if (args[0].equals("--write-probe-baseline")) {
            writeProbeBaseline(Paths.get(args[1]), Paths.get(args[2]), jarArgs(args, 3), false);
            return;
        }
        if (args[0].equals("--write-qr-baseline")) {
            writeProbeBaseline(Paths.get(args[1]), Paths.get(args[2]), jarArgs(args, 3), true);
            return;
        }
        Path dir = Paths.get(args[0]);
        Allowlist allow = Allowlist.read(Paths.get(args[1]));
        Allowlist probe = Allowlist.read(Paths.get(args[2]));
        Allowlist qr = Allowlist.read(Paths.get(args[3]));
        List<Path> jars = jarArgs(args, 5);
        List<String> issues = new ArrayList<>();
        List<Path> files = classFiles(dir);
        issues.addAll(forgedFileIssues(sourcePaths(Paths.get(args[4]))));
        Hierarchy h = Hierarchy.of(files, jars);
        for (Path f : files) {
            issues.addAll(check(Files.readAllBytes(f), allow, probe, qr, h));
        }
        if (files.isEmpty()) {
            issues.add("no class files found under " + dir);
        }
        if (issues.isEmpty()) {
            System.out.println("Class gate: " + files.size() + " classes checked, all within the allowlist");
            return;
        }
        for (String i : issues) {
            System.err.println("CLASS GATE: " + i);
        }
        System.err.println("Class gate FAILED: " + issues.size() + " breach(es)");
        System.exit(1);
    }

    private static List<Path> jarArgs(String[] args, int from) {
        List<Path> jars = new ArrayList<>();
        for (int i = from; i < args.length; i++) {
            jars.add(Paths.get(args[i]));
        }
        return jars;
    }

    private static List<Path> classFiles(Path dir) throws IOException {
        try (Stream<Path> s = Files.walk(dir)) {
            return s.filter(f -> f.toString().endsWith(".class")).sorted().collect(Collectors.toList());
        }
    }

    /** Every .java path under the source folder, relative with forward slashes. */
    private static List<String> sourcePaths(Path src) throws IOException {
        try (Stream<Path> s = Files.walk(src)) {
            return s.filter(f -> f.toString().toLowerCase().endsWith(".java"))
                    .map(f -> src.relativize(f).toString().replace('\\', '/')).sorted().collect(Collectors.toList());
        }
    }

    /**
     * S37, S45: TomTomClient.java, DriveService.java and ChargeService.java (any case) may exist only directly in com/zkerhub/link/app/, and
     * ReflectGate.java and Getprop.java only directly in com/zkerhub/link/readings/. A copy anywhere else could claim the exemption.
     */
    static List<String> forgedFileIssues(List<String> relativePaths) {
        List<String> issues = new ArrayList<>();
        for (String p : relativePaths) {
            String name = p.substring(p.lastIndexOf('/') + 1);
            for (String[] one : ONE_FILE) {
                if (name.equalsIgnoreCase(one[0]) && !p.equals(one[1] + name)) {
                    issues.add(p + ": a file named " + name + " is allowed only in " + one[1]);
                }
            }
        }
        return issues;
    }

    /**
     * S37: a class whose name has a dollar sign must be a real nested, local or anonymous class: its outer class is in the
     * build, starts the name, lists it in InnerClasses, and shares its source file. Otherwise the name is forged.
     */
    private static void nestingIssues(Parsed c, Hierarchy hier, List<String> issues) {
        if (c.self.indexOf('$') < 0) {
            return;
        }
        boolean found = false;
        String outer = null;
        for (String[] e : c.innerClasses) {
            if (e[0].equals(c.self)) {
                found = true;
                outer = e[1];
            }
        }
        if (found && outer == null) {
            outer = c.enclosing;
        }
        String why = null;
        Parsed o = outer == null ? null : hier.appClass(outer);
        if (!found || outer == null) {
            why = "its InnerClasses entry or enclosing class is missing";
        } else if (o == null) {
            why = "outer class " + outer + " does not exist";
        } else if (!c.self.startsWith(outer + "$")) {
            why = "outer class " + outer + " is not a prefix of the name";
        } else if (c.source == null || !c.source.equals(o.source)) {
            why = "source file " + c.source + " differs from the outer class's " + o.source;
        } else if (c.nestHost != null && !c.self.startsWith(c.nestHost + "$")) {
            why = "NestHost " + c.nestHost + " is not a prefix of the name";
        } else {
            boolean listed = false;
            for (String[] e : o.innerClasses) {
                listed |= e[0].equals(c.self);
            }
            if (!listed) {
                why = "outer class " + outer + " does not list it in InnerClasses";
            }
        }
        if (why != null) {
            issues.add(c.self + ": the name has a $ but it is not a real nested class (" + why + ")");
        }
    }

    /**
     * Writes every outside class and method the probe package refers to, one per line, for a human to review and commit.
     * Fails (writes nothing) if the probe breaks a rule or a class cannot be resolved.
     */
    static void writeProbeBaseline(Path dir, Path out, List<Path> jars, boolean qrClasses) throws IOException {
        List<Path> files = classFiles(dir);
        Hierarchy h = Hierarchy.of(files, jars);
        Set<String> collect = new java.util.TreeSet<>();
        List<String> issues = new ArrayList<>();
        for (Path f : files) {
            issues.addAll(check(Files.readAllBytes(f), new Allowlist(), new Allowlist(), new Allowlist(), h, collect, qrClasses));
        }
        if (!issues.isEmpty()) {
            for (String i : issues) {
                System.err.println("CLASS GATE: " + i);
            }
            System.err.println("Baseline NOT written: " + issues.size() + " breach(es)");
            System.exit(1);
        }
        List<String> lines = new ArrayList<>();
        lines.add(qrClasses
                ? "# Every outside class and method the io.nayuki.qrcodegen classes refer to (DECISIONS S43). Checked by ClassGate;"
                : "# Every outside class and method the com.zkerhub.link.readings classes refer to (DECISIONS S37). Checked by ClassGate;");
        lines.add("# the build never rewrites this file. Adding a line is a reviewed change. A plain line is a class reference,");
        lines.add("# \"owner#name\" is one method or field. Generated by: ClassGate --write-" + (qrClasses ? "qr" : "probe") + "-baseline <classes dir> <this file> <android.jar>");
        lines.addAll(collect);
        Files.write(out, (String.join("\n", lines) + "\n").getBytes(StandardCharsets.UTF_8));
        System.out.println((qrClasses ? "QR" : "Probe") + " baseline: " + collect.size() + " entries written to " + out);
    }

    /** Any network class: the app prefixes plus the probe deny list (the QR encoder gets no exception). */
    private static boolean netClass(String cls) {
        for (String p : NET_PREFIX) {
            if (cls.startsWith(p)) {
                return true;
            }
        }
        for (String p : PROBE_NET_DENY) {
            if (cls.startsWith(p)) {
                return true;
            }
        }
        return false;
    }

    private static boolean allowedPackage(String cls) {
        int slash = cls.lastIndexOf('/');
        String pkg = slash < 0 ? "" : cls.substring(0, slash);
        return pkg.equals("com/zkerhub/link/readings") || pkg.equals("io/nayuki/qrcodegen") || (pkg + "/").startsWith(APP);
    }

    /** The one-class rules need the class name AND its SourceFile (a forged TomTomClient$Evil lives in another file). */
    private static boolean isOneClass(String cls, String source, String base) {
        return (cls.equals(base) || cls.startsWith(base + "$")) && (base.substring(base.lastIndexOf('/') + 1) + ".java").equals(source);
    }

    static boolean denied(String owner, String member) {
        // S186c: the app reads PowerManager.isInteractive() (is the screen on), nothing else of it; WakeLock is a nested class, denied here too
        if (owner.equals("android/os/PowerManager")) {
            return member != null && !member.equals("isInteractive");
        }
        if (owner.startsWith("android/os/PowerManager$")) {
            return true;
        }
        // C21: the app obtains the resolver and hands it to Settings.Global.getInt; no method of the resolver may write, call or open anything, in any class
        if (owner.equals("android/content/ContentResolver") && member != null && CONTENT_DENIED.contains(member)) {
            return true;
        }
        for (String p : DENY_PREFIX) {
            boolean hit = p.indexOf('#') >= 0 ? (owner + "#" + member).equals(p)
                    : p.endsWith("/") ? owner.startsWith(p) : owner.equals(p) || owner.startsWith(p + "$");
            if (hit) {
                return true;
            }
        }
        if (owner.equals("java/lang/Class") && member != null && !member.equals("getName") && !member.equals("getSimpleName")) {
            return true;
        }
        if (member != null) {
            for (String m : DENY_MEMBER) {
                if (member.equals(m)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Issues for one class file. Empty means fine. */
    static List<String> check(byte[] bytes, Allowlist allow, Allowlist probe, Allowlist qr, Hierarchy hier) throws IOException {
        return check(bytes, allow, probe, qr, hier, null, false);
    }

    /** With {@code collect} set, probe references are recorded there instead of being checked against the baseline. */
    static List<String> check(byte[] bytes, Allowlist allow, Allowlist probe, Allowlist qr, Hierarchy hier, Set<String> collect,
            boolean collectQr) throws IOException {
        List<String> issues = new ArrayList<>();
        Parsed c;
        try {
            c = parse(bytes);
        } catch (IOException e) {
            issues.add(e.getMessage());
            return issues;
        }
        String self = c.self;
        if (!allowedPackage(self)) {
            issues.add(self + ": class is in a package other than com.zkerhub.link.readings, com.zkerhub.link.app or io.nayuki.qrcodegen");
        }
        nestingIssues(c, hier, issues);
        boolean app = (self + "/").startsWith(APP);
        boolean qrClass = (self + "/").startsWith(QR);
        if ((!app && !qrClass && !(self + "/").startsWith(PROBE)) || (collect != null && (app || qrClass != collectQr))) {
            return issues;
        }
        Run run = new Run(issues, c, allow, qrClass ? qr : probe, hier, app, collect);
        if (app && !isOneClass(self, c.source, CHARGE_CLASS)) {
            chargeServiceIssues(c, issues);
        }
        int n = c.n;
        int[] tag = c.tag;
        int[] a = c.a;
        int[] b = c.b;
        String[] utf = c.utf;
        for (int i = 1; i < n; i++) {
            switch (tag[i]) {
                case 7:
                    run.classRef(utf[a[i]], null, null);
                    break;
                case 9: case 10: case 11: {
                    String owner = utf[a[a[i]]];
                    String name = utf[a[b[i]]];
                    String desc = utf[b[b[i]]];
                    boolean meta = tag[i] != 9 && owner.equals(METAFACTORY_OWNER) && name.equals(METAFACTORY_NAME)
                            && desc.equals(METAFACTORY_DESC) && !c.called.contains(i);
                    if (!meta) {
                        run.classRef(owner, name, desc);
                        run.descriptor(desc, owner + "." + name);
                    }
                    break;
                }
                case 12: {
                    String desc = utf[b[i]];
                    if (!desc.equals(METAFACTORY_DESC)) {
                        run.descriptor(desc, utf[a[i]]);
                    }
                    break;
                }
                case 16:
                    run.descriptor(utf[a[i]], "method type");
                    break;
                case 17:
                    if (app) {
                        issues.add(self + ": uses a dynamic constant (not a plain lambda)");
                    }
                    break;
                case 18: {
                    int[] bm = c.bootstraps.get(a[i]);
                    boolean plain = false;
                    if (bm != null && tag[bm[0]] == 15) {
                        int ref = b[bm[0]];
                        plain = tag[ref] == 10 || tag[ref] == 11 ? utf[a[a[ref]]].equals(METAFACTORY_OWNER)
                                && utf[a[b[ref]]].equals(METAFACTORY_NAME) && utf[b[b[ref]]].equals(METAFACTORY_DESC) : false;
                    }
                    if (!plain && app) {
                        issues.add(self + ": invokedynamic " + utf[a[b[i]]] + " with a bootstrap that is not a plain lambda");
                    }
                    break;
                }
                case 19: case 20:
                    if (app) {
                        issues.add(self + ": module or package constant");
                    }
                    break;
                default:
                    break;
            }
        }
        for (String d : c.memberDescs) {
            run.descriptor(d, "declaration");
        }
        return issues;
    }

    private static boolean isChargeName(String name) {
        return name != null && (name.equals(CHARGE_CLASS) || name.startsWith(CHARGE_CLASS + "$"));
    }

    /**
     * C14: outside ChargeService itself, the only way to touch it is invokestatic ChargeService.start or .stop. A new, a field, any other
     * method, a class literal, a cast, a typed field or parameter, a subclass or an interface of it fails.
     */
    private static void chargeServiceIssues(Parsed c, List<String> issues) {
        if (isChargeName(c.superName) || c.interfaces.stream().anyMatch(ClassGate::isChargeName)) {
            issues.add(c.self + ": extends or implements ChargeService (it may only be started and stopped)");
        }
        for (int i = 1; i < c.n; i++) {
            if (c.tag[i] == 7 && isChargeName(c.utf[c.a[i]]) && c.classUsed.contains(i)) {
                issues.add(c.self + ": uses ChargeService as a class (new, cast, literal); only invokestatic start or stop is allowed");
            }
            if (c.tag[i] == 9 || c.tag[i] == 10 || c.tag[i] == 11) {
                String owner = c.utf[c.a[c.a[i]]];
                String name = c.utf[c.a[c.b[i]]];
                if (isChargeName(owner)) {
                    boolean ok = c.tag[i] == 10 && (name.equals("start") || name.equals("stop")) && c.staticCalled.contains(i);
                    if (!ok) {
                        issues.add(c.self + ": refers to ChargeService." + name + " (only invokestatic start or stop is allowed)");
                    }
                }
            }
            if (c.tag[i] == 1 && c.utf[i] != null && c.utf[i].contains("L" + CHARGE_CLASS)) {
                boolean desc = c.utf[i].startsWith("(") || c.utf[i].startsWith("L") || c.utf[i].startsWith("[");
                if (desc) {
                    issues.add(c.self + ": has a ChargeService type (" + c.utf[i] + "); only invokestatic start or stop is allowed");
                }
            }
        }
    }

    static Parsed parse(byte[] bytes) throws IOException {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes));
        if (in.readInt() != 0xCAFEBABE) {
            throw new IOException("not a class file");
        }
        in.readUnsignedShort();
        in.readUnsignedShort();
        Parsed c = new Parsed();
        int n = in.readUnsignedShort();
        c.n = n;
        int[] tag = new int[n];
        int[] a = new int[n];
        int[] b = new int[n];
        String[] utf = new String[n];
        c.tag = tag;
        c.a = a;
        c.b = b;
        c.utf = utf;
        for (int i = 1; i < n; i++) {
            int t = in.readUnsignedByte();
            tag[i] = t;
            switch (t) {
                case 1:
                    utf[i] = in.readUTF();
                    break;
                case 3:
                    c.ints.add(in.readInt());
                    break;
                case 4:
                    c.floats.add(Float.intBitsToFloat(in.readInt()));
                    break;
                case 5:
                    c.longs.add(in.readLong());
                    i++;
                    break;
                case 6:
                    c.doubles.add(Double.longBitsToDouble(in.readLong()));
                    i++;
                    break;
                case 7: case 8: case 16: case 19: case 20:
                    a[i] = in.readUnsignedShort();
                    break;
                case 9: case 10: case 11: case 12: case 17: case 18:
                    a[i] = in.readUnsignedShort();
                    b[i] = in.readUnsignedShort();
                    break;
                case 15:
                    a[i] = in.readUnsignedByte();
                    b[i] = in.readUnsignedShort();
                    break;
                default:
                    throw new IOException("unknown constant tag " + t);
            }
        }
        in.readUnsignedShort();
        c.self = utf[a[in.readUnsignedShort()]];
        int sup = in.readUnsignedShort();
        c.superName = sup == 0 ? null : utf[a[sup]];
        int ifaces = in.readUnsignedShort();
        for (int i = 0; i < ifaces; i++) {
            c.interfaces.add(utf[a[in.readUnsignedShort()]]);
        }
        for (int pass = 0; pass < 2; pass++) {
            int members = in.readUnsignedShort();
            for (int i = 0; i < members; i++) {
                in.readUnsignedShort();
                String name = utf[in.readUnsignedShort()];
                String desc = utf[in.readUnsignedShort()];
                c.members.add(name + ":" + desc);
                c.memberDescs.add(desc);
                int attrs = in.readUnsignedShort();
                for (int k = 0; k < attrs; k++) {
                    String an = utf[in.readUnsignedShort()];
                    int len = in.readInt();
                    if (pass == 1 && an.equals("Code")) {
                        in.readUnsignedShort();
                        in.readUnsignedShort();
                        int codeLen = in.readInt();
                        byte[] code = new byte[codeLen];
                        in.readFully(code);
                        scanCode(code, c.called, c.codeInts, c.staticCalled, c.classUsed);
                        in.skipBytes(len - 8 - codeLen);
                    } else {
                        in.skipBytes(len);
                    }
                }
            }
        }
        int count = in.readUnsignedShort();
        for (int i = 0; i < count; i++) {
            String an = utf[in.readUnsignedShort()];
            int len = in.readInt();
            if (an.equals("BootstrapMethods")) {
                int num = in.readUnsignedShort();
                for (int k = 0; k < num; k++) {
                    int handle = in.readUnsignedShort();
                    int args = in.readUnsignedShort();
                    for (int j = 0; j < args; j++) {
                        in.readUnsignedShort();
                    }
                    c.bootstraps.put(k, new int[] {handle});
                }
            } else if (an.equals("SourceFile")) {
                c.source = utf[in.readUnsignedShort()];
            } else if (an.equals("InnerClasses")) {
                int num = in.readUnsignedShort();
                for (int k = 0; k < num; k++) {
                    int inner = in.readUnsignedShort();
                    int outer = in.readUnsignedShort();
                    in.readUnsignedShort();
                    in.readUnsignedShort();
                    c.innerClasses.add(new String[] {utf[a[inner]], outer == 0 ? null : utf[a[outer]]});
                }
            } else if (an.equals("EnclosingMethod")) {
                c.enclosing = utf[a[in.readUnsignedShort()]];
                in.readUnsignedShort();
            } else if (an.equals("NestHost")) {
                c.nestHost = utf[a[in.readUnsignedShort()]];
            } else {
                in.skipBytes(len);
            }
        }
        return c;
    }

    /** Walks the bytecode instruction by instruction and records the operand of every invoke instruction. */
    private static void scanCode(byte[] c, Set<Integer> called, List<Integer> immediates, Set<Integer> staticCalled, Set<Integer> classUsed) throws IOException {
        int i = 0;
        try {
            while (i < c.length) {
                int op = c[i] & 0xff;
                int len;
                if (op == 0xaa) {
                    int p = (i + 4) & ~3;
                    len = p + 12 + (int32(c, p + 8) - int32(c, p + 4) + 1) * 4 - i;
                } else if (op == 0xab) {
                    int p = (i + 4) & ~3;
                    len = p + 8 + int32(c, p + 4) * 8 - i;
                } else if (op == 0xc4) {
                    len = (c[i + 1] & 0xff) == 0x84 ? 6 : 4;
                } else {
                    len = opLen(op);
                }
                if (op == 0x10) {
                    immediates.add((int) c[i + 1]);
                } else if (op == 0x11) {
                    immediates.add((int) (short) (((c[i + 1] & 0xff) << 8) | (c[i + 2] & 0xff)));
                } else if (op == 0x84) {
                    // iinc <local> <signed byte>: the constant of "s += 48"
                    immediates.add((int) c[i + 2]);
                } else if (op == 0xc4 && (c[i + 1] & 0xff) == 0x84) {
                    // wide iinc <local16> <signed short>
                    immediates.add((int) (short) (((c[i + 4] & 0xff) << 8) | (c[i + 5] & 0xff)));
                }
                if (op >= 0xb6 && op <= 0xb9) {
                    called.add(((c[i + 1] & 0xff) << 8) | (c[i + 2] & 0xff));
                }
                if (op == 0xb8) {
                    staticCalled.add(((c[i + 1] & 0xff) << 8) | (c[i + 2] & 0xff));
                }
                if (op == 0xbb || op == 0xbd || op == 0xc0 || op == 0xc1 || op == 0xc5 || op == 0x13) {
                    classUsed.add(((c[i + 1] & 0xff) << 8) | (c[i + 2] & 0xff));
                } else if (op == 0x12) {
                    classUsed.add(c[i + 1] & 0xff);
                }
                i += len;
            }
        } catch (ArrayIndexOutOfBoundsException e) {
            throw new IOException("bytecode could not be read");
        }
    }

    private static int int32(byte[] c, int p) {
        return ((c[p] & 0xff) << 24) | ((c[p + 1] & 0xff) << 16) | ((c[p + 2] & 0xff) << 8) | (c[p + 3] & 0xff);
    }

    private static int opLen(int op) {
        if (op == 0x10 || op == 0x12 || (op >= 0x15 && op <= 0x19) || (op >= 0x36 && op <= 0x3a) || op == 0xa9 || op == 0xbc) {
            return 2;
        }
        if (op == 0x11 || op == 0x13 || op == 0x14 || op == 0x84 || (op >= 0x99 && op <= 0xa8) || (op >= 0xb2 && op <= 0xb8)
                || op == 0xbb || op == 0xbd || op == 0xc0 || op == 0xc1 || op == 0xc6 || op == 0xc7) {
            return 3;
        }
        if (op == 0xb9 || op == 0xba || op == 0xc8 || op == 0xc9) {
            return 5;
        }
        return op == 0xc5 ? 4 : 1;
    }

    /** The references of one class, checked against the rules for its package. */
    private static final class Run {
        final List<String> issues;
        final String self;
        final String source;
        final Allowlist allow;
        final Allowlist probe;
        final Hierarchy hier;
        final boolean app;
        final Set<String> collect;

        Run(List<String> issues, Parsed c, Allowlist allow, Allowlist probe, Hierarchy hier, boolean app, Set<String> collect) {
            this(issues, c.self, c.source, allow, probe, hier, app, collect);
        }

        /** The same class, reporting into another list. */
        Run into(List<String> other) {
            return new Run(other, self, source, allow, probe, hier, app, collect);
        }

        private Run(List<String> issues, String self, String source, Allowlist allow, Allowlist probe, Hierarchy hier, boolean app,
                Set<String> collect) {
            this.issues = issues;
            this.self = self;
            this.source = source;
            this.allow = allow;
            this.probe = probe;
            this.hier = hier;
            this.app = app;
            this.collect = collect;
        }

        boolean isTomTom() {
            return isOneClass(self, source, NET_CLASS);
        }

        boolean isGitHub() {
            return isOneClass(self, source, GITHUB_CLASS);
        }

        boolean isApkProvider() {
            return isOneClass(self, source, APK_PROVIDER_CLASS);
        }

        /** The two classes that may start a foreground service: the drive and the charging tracker (C2, C5). */
        boolean isService() {
            return isOneClass(self, source, SERVICE_CLASS) || isOneClass(self, source, CHARGE_CLASS);
        }

        /** One reference to a class (member null) or to a member of it. {@code desc} is the member descriptor. */
        void classRef(String owner, String member, String desc) {
            String cls = owner;
            while (cls.startsWith("[")) {
                cls = cls.substring(1);
            }
            if (cls.startsWith("L") && cls.endsWith(";")) {
                cls = cls.substring(1, cls.length() - 1);
            } else if (cls.length() <= 1) {
                return;
            }
            if (!app) {
                probeRef(cls, member, desc);
                return;
            }
            // An allowlist entry with a descriptor admits that one overload and no other (S59)
            if (cls.startsWith(PROBE) && member != null && desc != null && allow.signatures.contains(cls + "#" + member + desc)) {
                return;
            }
            if (cls.startsWith(APP) && member != null && desc != null) {
                String decl = hier.declaring(cls, member, desc, new HashSet<String>());
                if (decl == null || decl.startsWith(APP)) {
                    direct(cls, member);
                } else if (decl.equals(UNRESOLVED)) {
                    issues.add(self + ": refers to " + cls + "." + member + " (cannot resolve where it is declared)");
                } else {
                    List<String> inner = new ArrayList<>();
                    into(inner).direct(decl, member);
                    for (String s : inner) {
                        issues.add(s + " [inherited through " + cls + "]");
                    }
                }
                return;
            }
            direct(cls, member);
        }

        /** A probe reference: the S31 network deny list first, then the S37 baseline of everything the probe uses today. */
        void probeRef(String cls, String member, String desc) {
            boolean qrSelf = self.startsWith(QR);
            // javac puts Class.desiredAssertionStatus in any class that uses assert; it reads a flag and nothing else
            boolean assertFlag = "java/lang/Class".equals(cls) && "desiredAssertionStatus".equals(member);
            if (qrSelf && !assertFlag && (denied(cls, member) || netClass(cls))) {
                issues.add(self + ": refers to " + (member == null ? cls : cls + "." + member) + " (never allowed to the QR encoder)");
                return;
            }
            if (!qrSelf && probeGateIssue(cls, member)) {
                return;
            }
            for (String p : qrSelf ? new String[0] : PROBE_NET_DENY) {
                if (cls.startsWith(p)) {
                    boolean ok = member == null ? PROBE_NET_CLASSES.contains(cls) : PROBE_NET_MEMBERS.contains(cls + "#" + member);
                    if (!ok) {
                        issues.add(self + ": refers to " + (member == null ? cls : cls + "." + member)
                                + " (the probe may only read local interface addresses)");
                        return;
                    }
                    break;
                }
            }
            if ((!qrSelf && cls.startsWith(PROBE)) || cls.startsWith(QR)) {
                if (member == null || desc == null) {
                    return;
                }
                String decl = hier.declaring(cls, member, desc, new HashSet<String>());
                if (decl == null || (!qrSelf && decl.startsWith(PROBE)) || decl.startsWith(QR)) {
                    return;
                }
                if (decl.equals(UNRESOLVED)) {
                    issues.add(self + ": refers to " + cls + "." + member + " (cannot resolve where it is declared)");
                    return;
                }
                cls = decl;
                if (!qrSelf && probeGateIssue(cls, member)) {
                    return;
                }
            }
            String entry = member == null ? cls : cls + "#" + member;
            if (collect != null) {
                collect.add(entry);
            } else if (!(member == null ? probe.classes.contains(cls) : probe.members.contains(entry))) {
                issues.add(self + ": refers to " + (member == null ? cls : cls + "." + member) + " (not on the probe baseline)");
            }
        }

        private static boolean named(String cls, String[] names) {
            for (String n : names) {
                if (n.endsWith("/") ? cls.startsWith(n) : cls.equals(n) || cls.startsWith(n + "$")) {
                    return true;
                }
            }
            return false;
        }

        /**
         * S44/S45: a probe reference to reflection or a shell. Some are never allowed; the rest only to the one class that
         * wraps them (found by class name and SourceFile, so a forged name gets nothing). True when it added an issue.
         */
        boolean probeGateIssue(String cls, String member) {
            if (cls.startsWith(PROBE) || cls.startsWith(QR)) {
                return false;
            }
            String what = member == null ? cls : cls + "." + member;
            if (named(cls, PROBE_NEVER_CLASS) || (cls.startsWith("dalvik/system/") && !cls.equals("dalvik/system/DexFile"))
                    || (member != null && PROBE_NEVER_MEMBER.contains(member))) {
                issues.add(self + ": refers to " + what + " (never allowed in the probe, ReflectGate and Getprop included)");
                return true;
            }
            boolean reflect = named(cls, REFLECT_ONLY_CLASS)
                    || (cls.equals("java/lang/Class") && member != null && !PROBE_CLASS_SAFE.contains(member));
            if (reflect && !isOneClass(self, source, REFLECT_CLASS)) {
                issues.add(self + ": refers to " + what + " (reflection is for ReflectGate only)");
                return true;
            }
            if (named(cls, SHELL_ONLY_CLASS) && !isOneClass(self, source, GETPROP_CLASS)) {
                issues.add(self + ": refers to " + what + " (shell commands are for Getprop only)");
                return true;
            }
            if (named(cls, DIGEST_ONLY_CLASS) && !isOneClass(self, source, RAWFORM_CLASS)) {
                issues.add(self + ": refers to " + what + " (digests are for RawForm only)");
                return true;
            }
            return false;
        }

        /** The rules for a reference whose owner is the class that really declares the member. */
        void direct(String cls, String member) {
            String what = member == null ? cls : cls + "." + member;
            if (member != null && (member.equals("startForeground") || member.equals("startForegroundService"))) {
                if (!isService()) {
                    issues.add(self + ": refers to " + what + " (foreground start is for DriveService and ChargeService only)");
                }
                return;
            }
            if (cls.startsWith(APP)) {
                if (cls.equals(KEYS_CLASS) && !self.equals(KEYS_CLASS) && !isTomTom()) {
                    issues.add(self + ": refers to " + what + " (the key is for TomTomClient only)");
                }
                return;
            }
            if (member == null && (LOOKUP.equals(cls) || METAFACTORY_OWNER.equals(cls) || "java/lang/invoke/MethodHandles".equals(cls))) {
                return;
            }
            if (denied(cls, member)) {
                issues.add(self + ": refers to " + what + " (never allowed)");
                return;
            }
            for (String p : NET_PREFIX) {
                if (cls.startsWith(p)) {
                    boolean allowedNet = isTomTom() || isGitHub()
                            || (isApkProvider() && cls.equals("android/net/Uri"));
                    if (!allowedNet) {
                        issues.add(self + ": refers to " + what + " (network classes are for TomTomClient and GitHubClient only)");
                    }
                    return;
                }
            }
            boolean ok = member == null
                    ? allow.classes.contains(cls) || allow.classesWithMembers.contains(cls)
                    : allow.classes.contains(cls) || allow.members.contains(cls + "#" + member);
            if (!ok) {
                issues.add(self + ": refers to " + what + " (not on the allowlist)");
            }
        }

        void descriptor(String desc, String via) {
            Matcher m = DESC_CLASS.matcher(desc);
            while (m.find()) {
                List<String> inner = new ArrayList<>();
                into(inner).classRef(m.group(1), null, null);
                for (String s : inner) {
                    issues.add(s + " [in descriptor of " + via + "]");
                }
            }
        }
    }
}
