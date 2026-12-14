package com.smokemeet.app;

import org.jetbrains.annotations.NotNull;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Suite;
import org.junit.runners.model.InitializationError;
import org.junit.runners.model.RunnerBuilder;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Modifier;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Single-click JUnit 4 suite that automatically discovers and runs all unit tests under
 * {@code com.smokemeet.app}.
 */
@RunWith(AllUnitTests.AutoDiscoverSuite.class)
public class AllUnitTests {

    /**
     * Custom {@link Suite} runner discovering test classes dynamically in the test package.
     */
    public static class AutoDiscoverSuite extends Suite {

        public AutoDiscoverSuite(Class<?> suiteClass, RunnerBuilder builder) throws InitializationError {
            super(builder, suiteClass, discoverTestClasses(suiteClass));
        }

        @NotNull
        private static Class<?>[] discoverTestClasses(@NotNull Class<?> suiteClass) throws InitializationError {
            var codeSource = suiteClass.getProtectionDomain().getCodeSource();
            if (codeSource == null) {
                throw new InitializationError("Unable to locate compiled test classes");
            }

            try {
                Path classesRoot = Path.of(codeSource.getLocation().toURI());
                var packagePath = suiteClass.getPackageName().replace('.', '/');
                Path packageRoot = classesRoot.resolve(packagePath);
                if (!Files.isDirectory(packageRoot)) {
                    throw new InitializationError("Test package directory not found: " + packageRoot);
                }

                List<Class<?>> discovered = new ArrayList<>();
                try (var paths = Files.walk(packageRoot)) {
                    paths.filter(Files::isRegularFile)
                            .filter(path -> path.getFileName().toString().endsWith(".class"))
                            .sorted(Comparator.comparing(Path::toString))
                            .forEach(path -> collectIfTestClass(
                                    classesRoot, path, suiteClass, discovered
                            ));
                }
                return discovered.toArray(new Class<?>[0]);
            } catch (IOException | URISyntaxException e) {
                throw new InitializationError(e);
            }
        }

        private static void collectIfTestClass(
                @NotNull Path classesRoot,
                @NotNull Path classFile,
                @NotNull Class<?> suiteClass,
                @NotNull List<Class<?>> discovered
        ) {
            var relative = classesRoot.relativize(classFile).toString();
            var className = relative
                    .substring(0, relative.length() - ".class".length())
                    .replace(File.separatorChar, '.');
            if (className.contains("$") || className.equals(suiteClass.getName())) {
                return;
            }

            try {
                Class<?> candidate = Class.forName(className, false, suiteClass.getClassLoader());
                if (isRunnableTestClass(candidate)) {
                    discovered.add(candidate);
                }
            } catch (ClassNotFoundException ignored) {
                // Skip classes that cannot be loaded from the test classpath.
            }
        }

        private static boolean isRunnableTestClass(@NotNull Class<?> candidate) {
            if (Modifier.isAbstract(candidate.getModifiers())) {
                return false;
            }
            if (candidate.isAnnotationPresent(RunWith.class)) {
                return true;
            }
            for (var method : candidate.getMethods()) {
                if (method.isAnnotationPresent(Test.class)) {
                    return true;
                }
            }
            return false;
        }
    }
}
