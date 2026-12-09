package com.fathzer.plugin.loader.jar;

import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;

import com.fathzer.plugin.loader.PluginLoader;
import com.fathzer.plugin.loader.utils.FileUtils;
import com.fathzer.plugin.loader.ClassNameBuilder;
import com.fathzer.plugin.loader.InstanceBuilder;

/** A class able to load plugins from jar files contained in a folder.
 */
public class JarPluginLoader extends PluginLoader<Path> {
	private final ClassLoader parent;

	/** Constructor.
	 * <br>By default, the class name of the plugins are searched with a {@link ServiceClassNameBuilder}.
	 * <br>The plugins are instantiated using their public no argument constructor.
	 * <br>This makes the default behaviour quite similar to {@link java.util.ServiceLoader}
	 * @see #withClassNameBuilder(ClassNameBuilder)
	 * @see #withInstanceBuilder(InstanceBuilder)
	 */
	public JarPluginLoader() {
		this(ClassLoader.getSystemClassLoader());
	}

	/** Constructor.
	 * <br>Same as {@link #JarPluginLoader()}, with a parent for the class loaders of the jar files.
	 * @param parent The parent of the class loaders. The plugins can use its classes (for instance the ones of the application).
	 * It is null for the bootstrap class loader.
	 */
	public JarPluginLoader(ClassLoader parent) {
		super(ServiceClassNameBuilder.INSTANCE);
		this.parent = parent;
	}
	
	/** Builds the classloader that will be used to load the plugin classes.
	 * <br>The default implementation returns a {@link URLClassLoader} on the <i>jarFile</i>'s url, with the parent given to the constructor.
	 * <br>You may override this method if you want to change this behaviour.
	 * @param jarFile the jar file passed to {@link #getPlugins(Object, Class)}
	 * @return A classloader.  
	 */
	@Override
	protected ClassLoader buildClassLoader(Path jarFile) {
		return new URLClassLoader(new URL[]{FileUtils.getURL(jarFile)}, parent);
	}
}
