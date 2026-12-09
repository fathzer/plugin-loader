package com.fathzer.plugin.loader.jar;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.fathzer.plugin.loader.PluginLoader;
import com.fathzer.plugin.loader.utils.FileUtils;

class FolderPluginLoaderTest {
	@TempDir
	Path tmp;

	private Path folder(String name) throws IOException {
		return Files.createDirectories(tmp.resolve(name));
	}

	/** Builds a folder with the jar of a helper class and the jar of a plugin that needs it. */
	private Path plugin(String folder, String helperValue) throws IOException {
		final Path directory = folder(folder);
		final Path helper = directory.resolve("helper.jar");
		TestJars.helper(helper, "Helper", helperValue);
		TestJars.plugin(directory.resolve("plugin.jar"), "Plugin", "\"plugin-\" + Helper.name()", helper);
		return directory;
	}

	private static List<String> values(List<Supplier> plugins) {
		final List<String> result = new ArrayList<>();
		for (Supplier<?> plugin : plugins) {
			result.add(String.valueOf(plugin.get()));
		}
		return result;
	}

	@SuppressWarnings({ "rawtypes", "unchecked" })
	private static List<String> load(Path folder) throws IOException {
		return values((List) new FolderPluginLoader().getPlugins(folder, Supplier.class));
	}

	@Test
	void testTheJarsOfAFolderSeeEachOther() throws IOException {
		// The plugin is in a jar, the class it needs is in another one
		assertEquals(java.util.Collections.singletonList("plugin-one"), load(plugin("a", "one")));
	}

	@Test
	void testTheFoldersAreIsolated() throws IOException {
		// The two folders have a class with the same name, that does not do the same thing
		final Path a = plugin("a", "one");
		final Path b = plugin("b", "two");

		assertEquals(java.util.Collections.singletonList("plugin-one"), load(a));
		assertEquals(java.util.Collections.singletonList("plugin-two"), load(b));
	}

	@Test
	void testTheFirstJarInAlphabeticalOrderWinsWhenTwoJarsHaveTheSameClass() throws IOException {
		final Path directory = folder("duplicates");
		TestJars.helper(directory.resolve("2-second.jar"), "Helper", "second");
		TestJars.helper(directory.resolve("1-first.jar"), "Helper", "first");
		TestJars.plugin(directory.resolve("3-plugin.jar"), "Plugin", "\"plugin-\" + Helper.name()", directory.resolve("1-first.jar"));

		assertEquals(java.util.Collections.singletonList("plugin-first"), load(directory));
	}

	@Test
	void testThePluginsOfAllTheJarsAreLoaded() throws IOException {
		final Path directory = folder("many");
		TestJars.plugin(directory.resolve("a.jar"), "PluginA", "\"a\"");
		TestJars.plugin(directory.resolve("b.jar"), "PluginB", "\"b\"");

		assertEquals(java.util.Arrays.asList("a", "b"), load(directory));
	}

	@Test
	void testThePluginsSeeTheClassesOfTheParent() throws IOException {
		final Path directory = folder("parent");
		TestJars.plugin(directory.resolve("plugin.jar"), "Plugin", "com.fathzer.plugin.loader.PluginLoader.class.getName()");

		// The default parent is the system class loader, that has the classes of the library
		assertEquals(java.util.Collections.singletonList(PluginLoader.class.getName()), load(directory));
		// A parent can be given
		final ClassLoader parent = FolderPluginLoaderTest.class.getClassLoader();
		@SuppressWarnings({ "rawtypes", "unchecked" })
		final List<Supplier> plugins = (List) new FolderPluginLoader(parent).getPlugins(directory, Supplier.class);
		assertEquals(java.util.Collections.singletonList(PluginLoader.class.getName()), values(plugins));
		assertSame(parent, plugins.get(0).getClass().getClassLoader().getParent());
	}

	@Test
	void testNothingIsLoadedFromAFolderWithoutPlugin() throws IOException {
		final Path directory = folder("none");
		assertTrue(load(directory).isEmpty());

		// The jars have no declaration of the service
		final Path helper = directory.resolve("helper.jar");
		TestJars.helper(helper, "Helper", "one");
		Files.write(directory.resolve("readme.txt"), "Not a jar".getBytes(StandardCharsets.UTF_8));
		assertTrue(load(directory).isEmpty());
	}

	@Test
	void testTheJarsOfTheSubFoldersAreNotSearched() throws IOException {
		final Path directory = folder("nested");
		TestJars.plugin(folder("nested/deeper").resolve("plugin.jar"), "Plugin", "\"deeper\"");

		assertTrue(load(directory).isEmpty());
	}

	@Test
	void testAFolderThatCanNotBeReadIsAnError() throws IOException {
		assertThrows(IOException.class, () -> load(tmp.resolve("missing")));

		// A jar that is not a jar makes the plugin incomplete: it is reported with the name of the jar
		final Path directory = plugin("broken", "one");
		Files.write(directory.resolve("0-broken.jar"), "Not a jar".getBytes(StandardCharsets.UTF_8));
		final IOException e = assertThrows(IOException.class, () -> load(directory));
		assertTrue(e.getMessage().contains("0-broken.jar"), e.getMessage());
	}

	@Test
	void testTheJarPluginLoaderCanHaveAParent() throws IOException {
		final Path directory = folder("single");
		final Path helper = directory.resolve("helper.jar");
		TestJars.helper(helper, "Helper", "from the parent");
		final Path plugin = folder("plugin").resolve("plugin.jar");
		TestJars.plugin(plugin, "Plugin", "\"plugin-\" + Helper.name()", helper);

		// The helper is not in the jar of the plugin, a parent that has it is needed
		try (URLClassLoader parent = new URLClassLoader(new URL[] { FileUtils.getURL(helper) }, FolderPluginLoaderTest.class.getClassLoader())) {
			@SuppressWarnings({ "rawtypes", "unchecked" })
			final List<Supplier> plugins = (List) new JarPluginLoader(parent).getPlugins(plugin, Supplier.class);
			assertEquals(java.util.Collections.singletonList("plugin-from the parent"), values(plugins));
		}
	}
}
