package dev.golem.harness.cli;

import com.sun.source.tree.AnnotationTree;
import com.sun.source.tree.AssignmentTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.LiteralTree;
import com.sun.source.tree.NewArrayTree;
import com.sun.source.tree.Tree;
import com.sun.source.util.JavacTask;
import dev.golem.harness.api.HarnessException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

/**
 * A scenario's {@code @Runs} needs, read from the source text without compiling it, so several hundred scenarios can be
 * listed or planned in a second. {@code ownChecks} says the source throws failures itself instead of using Expect.
 */
public record ScenarioFile(Path file, String name, List<String> on, List<String> with, List<String> env, List<String> tags,
                           String manual, boolean keepState, boolean ownChecks) {

    /** The scenario of a file name, bare or as a path. */
    public static ScenarioFile of(String given) {
        Path source = Path.of(given);
        if (!Files.exists(source)) source = Paths.scenarios().resolve(given);
        if (!Files.exists(source)) source = Paths.scenarios().resolve(given + ".java");
        if (!Files.exists(source)) throw new HarnessException("no such scenario: " + given);
        return read(List.of(source)).get(0);
    }

    /** Every scenario in the mod's scenarios folder, by name. */
    public static List<ScenarioFile> all() throws IOException {
        try (Stream<Path> files = Files.list(Paths.scenarios())) {
            return read(files.filter(file -> file.toString().endsWith(".java")).sorted().toList());
        }
    }

    static List<ScenarioFile> read(List<Path> files) {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) throw new HarnessException("no Java compiler: run the harness on a JDK, not a JRE");
        List<ScenarioFile> out = new ArrayList<>();
        try (StandardJavaFileManager manager = compiler.getStandardFileManager(null, null, StandardCharsets.UTF_8)) {
            JavacTask task = (JavacTask) compiler.getTask(null, manager, null, List.of("-proc:none"), null,
                    manager.getJavaFileObjectsFromPaths(files));
            for (CompilationUnitTree unit : task.parse()) out.add(read(unit));
        } catch (IOException e) {
            throw new HarnessException("cannot read scenarios: " + e.getMessage(), e);
        }
        return out;
    }

    private static ScenarioFile read(CompilationUnitTree unit) throws IOException {
        JavaFileObject source = unit.getSourceFile();
        Path file = Path.of(source.toUri());
        String name = file.getFileName().toString().replaceFirst("\\.java$", "");
        Map<String, Object> values = new HashMap<>();
        for (Tree type : unit.getTypeDecls()) {
            if (!(type instanceof ClassTree declared) || !declared.getSimpleName().contentEquals(name)) continue;
            for (AnnotationTree annotation : declared.getModifiers().getAnnotations()) {
                if (!annotation.getAnnotationType().toString().equals("Runs")) continue;
                for (ExpressionTree argument : annotation.getArguments()) {
                    AssignmentTree assignment = (AssignmentTree) argument;
                    values.put(assignment.getVariable().toString(), literal(name, assignment.getExpression()));
                }
            }
        }
        return new ScenarioFile(file, name, strings(values.get("on")), strings(values.get("with")), strings(values.get("env")),
                strings(values.get("tags")), (String) values.getOrDefault("manual", ""),
                (Boolean) values.getOrDefault("keepState", false),
                source.getCharContent(true).toString().contains("throw new "));
    }

    private static Object literal(String name, ExpressionTree expression) {
        if (expression instanceof LiteralTree literal) return literal.getValue();
        if (expression instanceof NewArrayTree array && array.getInitializers() != null) {
            List<String> out = new ArrayList<>();
            for (ExpressionTree element : array.getInitializers()) out.add((String) literal(name, element));
            return out;
        }
        throw new HarnessException(name + ": @Runs takes plain literals, not " + expression);
    }

    @SuppressWarnings("unchecked")
    private static List<String> strings(Object value) {
        if (value == null) return List.of();
        return value instanceof String one ? List.of(one) : List.copyOf((List<String>) value);
    }

    public boolean supports(Nodes.Node node) {
        return on.isEmpty() || on.stream().anyMatch(node::matches);
    }

    /** The mod flags this scenario needs, as Gradle properties. */
    public Map<String, String> props() {
        Map<String, String> props = new TreeMap<>();
        for (String option : with) {
            if (option.startsWith("!")) props.put(option.substring(1) + ".run", "false");
            else props.put(option + ".run", "true");
        }
        return props;
    }

    /** Why the scenario cannot run on this node of a client launched with {@code launched}; null when it can. */
    public String skipReason(Nodes.Node node, Map<String, String> launched) {
        if (!supports(node)) return "runs on " + String.join(", ", on);
        for (String key : env) {
            String value = System.getenv(key);
            if (value == null || value.isBlank()) return "needs the environment variable " + key;
        }
        for (Map.Entry<String, String> need : props().entrySet()) {
            if (!need.getValue().equals(launched.get(need.getKey()))) {
                return "needs a client started with " + LaunchProps.describe(props());
            }
        }
        return null;
    }
}
