package com.fathzer.plugin.loader.jar;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.fathzer.plugin.loader.ClassNameBuilder;
import com.fathzer.plugin.loader.InstanceBuilder;
import com.fathzer.plugin.loader.PluginLoader;
import com.fathzer.plugin.loader.utils.FileUtils;

/** A class able to load plugins from a plugin folder: a folder that contains the jar files of a plugin and the jar files it depends on.
 * <br>All the jar files of the folder are loaded by the same class loader, so they see each other. The jar files of the sub folders are ignored.
 * <br>Two different folders have different class loaders: the plugins they contain do not see each other and can use different versions of the same library.
 * <br>The jar files are searched in alphabetical order: if two jar files have the same class, the first one wins.
 * <br>The plugins are searched in all the jar files of the folder, a jar file that can't be read makes {@link #getPlugins(Object, Class)} throw an {@link IOException}.
 * @see JarPluginLoader
 */
public class FolderPluginLoader extends PluginLoader<Path> {
	private final ClassLoader parent;

	/** Constructor.
	 * <br>The parent of the class loaders is the system class loader.
	 * <br>By default, the class names of the plugins are searched with a {@link ServiceClassNameBuilder} in all the jar files of the folder.
	 * <br>The plugins are instantiated using their public no argument constructor.
	 * @see #withClassNameBuilder(ClassNameBuilder)
	 * @see #withInstanceBuilder(InstanceBuilder)
	 */
	public FolderPluginLoader() {
		this(ClassLoader.getSystemClassLoader());
	}

	/** Constructor.
	 * @param parent The parent of the class loaders. The plugins can use its classes, and the classes it has win over the ones of the folder.
	 * It is usually the class loader of the application. It is null for the bootstrap class loader.
	 */
	public FolderPluginLoader(ClassLoader parent) {
		super(FolderPluginLoader::getClassNames);
		this.parent = parent;
	}

	private static Set<String> getClassNames(Path folder, Class<?> aClass) throws IOException {
		final Set<String> names = new LinkedHashSet<>();
		for (Path jar : getJars(folder)) {
			try {
				names.addAll(ServiceClassNameBuilder.INSTANCE.get(jar, aClass));
			} catch (IOException e) {
				throw new IOException("Unable to read " + jar.getFileName() + ": " + e.getMessage(), e);
			}
		}
		return names;
	}

	private static List<Path> getJars(Path folder) throws IOException {
		final List<Path> jars = new ArrayList<>(FileUtils.getJarFiles(folder, 1));
		Collections.sort(jars);
		return jars;
	}

	/** Builds the class loader of a folder.
	 * <br>The default implementation returns a {@link URLClassLoader} on the urls of the jar files of the folder.
	 * @param folder The folder passed to {@link #getPlugins(Object, Class)}
	 * @return A class loader
	 */
	@Override
	protected ClassLoader buildClassLoader(Path folder) {
		try {
			final List<Path> jars = getJars(folder);
			final URL[] urls = new URL[jars.size()];
			for (int i = 0; i < urls.length; i++) {
				urls[i] = FileUtils.getURL(jars.get(i));
			}
			return new URLClassLoader(urls, parent);
		} catch (IOException e) {
			throw new IllegalArgumentException(e);
		}
	}
}
