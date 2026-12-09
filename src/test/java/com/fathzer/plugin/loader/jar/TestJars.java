package com.fathzer.plugin.loader.jar;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.stream.Stream;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;

/** Builds jars at test time: a jar contains a class compiled from its source, and, optionally, the declaration of a service it implements. */
final class TestJars {
	/** The package of the classes of the test jars. */
	static final String PACKAGE = "folderplugin";

	private TestJars() {
		// Utility class
	}

	/** Builds the jar of a class that other classes use.
	 * @param jar The jar to create
	 * @param name The name of the class
	 * @param value What its <i>name()</i> static method returns
	 * @throws IOException if the jar can't be built
	 */
	static void helper(Path jar, String name, String value) throws IOException {
		build(jar, name, "package " + PACKAGE + ";\npublic class " + name + " { public static String name() { return \"" + value + "\"; } }", null);
	}

	/** Builds the jar of a plugin (a {@link java.util.function.Supplier}).
	 * @param jar The jar to create
	 * @param name The name of the plugin class
	 * @param expression The java expression that the plugin returns
	 * @param classpath The jars that are needed to compile the plugin (they are not copied in the jar)
	 * @throws IOException if the jar can't be built
	 */
	static void plugin(Path jar, String name, String expression, Path... classpath) throws IOException {
		build(jar, name, "package " + PACKAGE + ";\npublic class " + name + " implements java.util.function.Supplier<String> { public String get() { return "
				+ expression + "; } }", PACKAGE + "." + name, classpath);
	}

	private static void build(Path jar, String name, String source, String service, Path... classpath) throws IOException {
		final Path work = Files.createTempDirectory(jar.getParent(), "build");
		try {
			final Path file = work.resolve(name + ".java");
			Files.write(file, source.getBytes(StandardCharsets.UTF_8));
			final Path classes = Files.createDirectory(work.resolve("classes"));
			final StringBuilder cp = new StringBuilder(System.getProperty("java.class.path"));
			for (Path path : classpath) {
				cp.append(File.pathSeparator).append(path);
			}
			final JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
			final List<String> args = new ArrayList<>();
			args.add("-d");
			args.add(classes.toString());
			args.add("-cp");
			args.add(cp.toString());
			args.add(file.toString());
			if (compiler.run(null, null, null, args.toArray(new String[0])) != 0) {
				throw new IOException("The test class can't be compiled");
			}
			try (OutputStream out = Files.newOutputStream(jar); JarOutputStream jarOut = new JarOutputStream(out)) {
				add(jarOut, PACKAGE + "/" + name + ".class", Files.readAllBytes(classes.resolve(PACKAGE).resolve(name + ".class")));
				if (service != null) {
					add(jarOut, "META-INF/services/java.util.function.Supplier", service.getBytes(StandardCharsets.UTF_8));
				}
			}
		} finally {
			try (Stream<Path> files = Files.walk(work)) {
				files.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete());
			}
		}
	}

	private static void add(JarOutputStream jar, String name, byte[] content) throws IOException {
		jar.putNextEntry(new JarEntry(name));
		jar.write(content);
		jar.closeEntry();
	}
}
