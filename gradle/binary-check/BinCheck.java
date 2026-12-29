import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.FieldModel;
import java.lang.classfile.MethodModel;
import java.lang.classfile.constantpool.ClassEntry;
import java.lang.classfile.constantpool.FieldRefEntry;
import java.lang.classfile.constantpool.InterfaceMethodRefEntry;
import java.lang.classfile.constantpool.MemberRefEntry;
import java.lang.classfile.constantpool.PoolEntry;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.jar.JarFile;

/**
 * Binary compatibility check, run by the Gradle task {@code binaryCompatibility}: every class, method and field the
 * extension's own classes refer to in the server's API (org.bukkit, io.papermc, net.kyori, ...), in UniversalAdmin's API
 * and in the API of the plugin it connects must exist in a given classpath - the oldest or newest supported versions of
 * all three. Compiling against one version does not prove this for the others: a method whose return type changed between
 * Adventure 4 (Paper 1.21) and Adventure 5 (Paper 26) compiles fine and fails with NoSuchMethodError on the other
 * version. Every class is also linked against that classpath, because the JVM verifies a class as a whole: a single use
 * of a missing interface can stop a class from loading that never gets to that line.
 *
 * <p>The same check as in UniversalAdmin's own build, extended by the two plugin APIs, the linking and the list of what
 * may be missing.
 *
 * <p>Usage: {@code java BinCheck.java <extension.jar> <file listing the classpath jars, one per line> [<file listing what
 * may be missing>]}. That last file names what the extension uses only after checking the running version, one per line:
 * a class or member of an API ({@code dev/universaladmin/localization/LocaleScope},
 * {@code dev/universaladmin/extension/ExtensionManager.updatesFrom}) or one of the extension's own classes that is only
 * loaded then. Needs Java 25 (java.lang.classfile); exits with 1 if anything does not resolve.
 */
public class BinCheck {

    static final List<String> CHECKED = List.of("org/bukkit/", "io/papermc/", "com/destroystokyo/", "net/kyori/",
            "net/md_5/", "org/spigotmc/", "com/mojang/brigadier/", "com/google/gson/", "com/google/common/", "org/slf4j/",
            "org/apache/logging/", "org/jetbrains/annotations/", "it/unimi/",
            // UniversalAdmin and the plugins and libraries the official extensions connect
            "dev/universaladmin/", "net/dv8tion/jda/", "me/clip/placeholderapi/", "de/maxhenkel/voicechat/", "me/neznamy/tab/");

    static final Map<String, byte[]> api = new HashMap<>();
    static final Map<String, Optional<ClassModel>> parsed = new HashMap<>();
    static final Set<String> optional = new TreeSet<>();

    public static void main(String[] args) throws Exception {
        Path pluginJar = Path.of(args[0]);
        List<URL> classpath = new ArrayList<>(List.of(pluginJar.toUri().toURL()));
        if (args.length > 2) {
            Files.readAllLines(Path.of(args[2])).stream().map(String::trim)
                    .filter(line -> !line.isEmpty() && !line.startsWith("#")).forEach(optional::add);
        }
        for (String line : Files.readAllLines(Path.of(args[1]))) {
            if (line.isBlank() || !line.endsWith(".jar")) {
                continue;
            }
            classpath.add(Path.of(line.trim()).toUri().toURL());
            try (JarFile jar = new JarFile(line.trim())) {
                jar.stream().filter(e -> e.getName().endsWith(".class")).forEach(e -> {
                    try {
                        api.putIfAbsent(e.getName().substring(0, e.getName().length() - 6), jar.getInputStream(e).readAllBytes());
                    } catch (Exception ex) {
                        throw new RuntimeException(ex);
                    }
                });
            }
        }
        Set<String> own = new TreeSet<>();
        List<ClassModel> ownModels = new ArrayList<>();
        try (JarFile jar = new JarFile(pluginJar.toFile())) {
            for (var e : jar.stream().toList()) {
                if (e.getName().endsWith(".class") && !e.getName().contains("META-INF")) {
                    ClassModel model = ClassFile.of().parse(jar.getInputStream(e).readAllBytes());
                    own.add(model.thisClass().asInternalName());
                    ownModels.add(model);
                }
            }
        }
        Map<String, Set<String>> problems = new TreeMap<>();
        for (ClassModel model : ownModels) {
            String user = model.thisClass().asInternalName();
            if (!user.startsWith("dev/universaladmin/") || optional.contains(user)) {
                continue; // shaded libraries are not ours to fix
            }
            for (PoolEntry entry : model.constantPool()) {
                if (entry instanceof ClassEntry ce) {
                    String name = element(ce.asInternalName());
                    if (checked(name) && !own.contains(name) && !api.containsKey(name) && !optional.contains(name)) {
                        problems.computeIfAbsent("missing class " + name, k -> new TreeSet<>()).add(user);
                    }
                } else if (entry instanceof MemberRefEntry ref) {
                    String owner = element(ref.owner().asInternalName());
                    if (!checked(owner) || own.contains(owner) || owner.startsWith("[")) {
                        continue;
                    }
                    if (!api.containsKey(owner)) {
                        continue; // reported as missing class
                    }
                    String name = ref.name().stringValue();
                    String type = ref.type().stringValue();
                    boolean field = ref instanceof FieldRefEntry;
                    if (!optional.contains(owner + "." + name) && !resolves(owner, name, type, field, new TreeSet<>())) {
                        String kind = field ? "field " : (ref instanceof InterfaceMethodRefEntry ? "imethod " : "method ");
                        problems.computeIfAbsent(kind + owner + "." + name + type, k -> new TreeSet<>()).add(user);
                    }
                }
            }
        }
        link(own, classpath, problems);
        System.out.println(problems.size() + " binary compatibility problem(s) against " + Path.of(args[1]).getFileName());
        problems.forEach((problem, users) -> System.out.println("  " + problem + "\n      used by " + users));
        System.exit(problems.isEmpty() ? 0 : 1);
    }

    /** Links every class of the extension without running it; asking for its constructors is what makes the JVM do that. */
    static void link(Set<String> own, List<URL> classpath, Map<String, Set<String>> problems) throws Exception {
        try (URLClassLoader loader = new URLClassLoader(classpath.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
            for (String name : own) {
                if (optional.contains(name)) {
                    continue;
                }
                try {
                    Class.forName(name.replace('/', '.'), false, loader).getDeclaredConstructors();
                } catch (ClassNotFoundException | LinkageError e) {
                    problems.computeIfAbsent("does not link: " + e, k -> new TreeSet<>()).add(name);
                }
            }
        }
    }

    static String element(String name) {
        while (name.startsWith("[")) {
            name = name.substring(1);
        }
        if (name.startsWith("L") && name.endsWith(";")) {
            name = name.substring(1, name.length() - 1);
        }
        return name;
    }

    static boolean checked(String name) {
        return CHECKED.stream().anyMatch(name::startsWith);
    }

    static Optional<ClassModel> model(String name) {
        return parsed.computeIfAbsent(name, n -> {
            byte[] bytes = api.get(n);
            if (bytes == null) {
                // JDK classes come from the running JDK (the plugin is compiled with --release 21 against it).
                try (var in = ClassLoader.getSystemResourceAsStream(n + ".class")) {
                    bytes = in == null ? null : in.readAllBytes();
                } catch (java.io.IOException e) {
                    bytes = null;
                }
            }
            return bytes == null ? Optional.empty() : Optional.of(ClassFile.of().parse(bytes));
        });
    }

    /** Looks the member up in the class, its superclasses and interfaces; a JDK supertype counts as resolved. */
    static boolean resolves(String owner, String name, String type, boolean field, Set<String> seen) {
        if (!seen.add(owner)) {
            return false;
        }
        Optional<ClassModel> model = model(owner);
        if (model.isEmpty()) {
            return !checked(owner) && !owner.startsWith("java/"); // a library outside the checked packages
        }
        ClassModel m = model.get();
        if (field) {
            for (FieldModel f : m.fields()) {
                if (f.fieldName().stringValue().equals(name) && f.fieldType().stringValue().equals(type)) {
                    return true;
                }
            }
        } else {
            for (MethodModel method : m.methods()) {
                if (method.methodName().stringValue().equals(name) && method.methodType().stringValue().equals(type)) {
                    return true;
                }
            }
        }
        if (m.superclass().isPresent() && resolves(m.superclass().get().asInternalName(), name, type, field, seen)) {
            return true;
        }
        for (ClassEntry iface : m.interfaces()) {
            if (resolves(iface.asInternalName(), name, type, field, seen)) {
                return true;
            }
        }
        return false;
    }
}
