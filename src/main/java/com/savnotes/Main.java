package com.savnotes;

import com.sun.faces.config.FacesInitializer;
import org.apache.catalina.Context;
import org.apache.catalina.startup.Tomcat;
import org.apache.catalina.servlets.DefaultServlet;
import org.jboss.weld.environment.servlet.EnhancedListener;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Collections;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Embedded Tomcat 10.1 launcher for Jakarta Faces + Weld CDI.
 */
public class Main {
    private static final String WEBAPP_PREFIX = "BOOT-INF/classes/webapp/";
    private static final String APP_CLASSES_PREFIX = "BOOT-INF/classes/com/";

    public static void main(String[] args) throws Exception {
        int port = resolvePort(args);
        Path webAppDir = resolveWebAppDirectory();

        Tomcat tomcat = new Tomcat();
        tomcat.setPort(port);
        tomcat.getConnector();

        Path baseDir = Files.createTempDirectory("sn-tomcat-base-");
        tomcat.setBaseDir(baseDir.toAbsolutePath().toString());

        Context ctx = tomcat.addContext("", webAppDir.toAbsolutePath().toString());
        ctx.setParentClassLoader(Main.class.getClassLoader());
        ctx.addWelcomeFile("index.html");
        ctx.addWelcomeFile("index.xhtml");
        ctx.setSessionTimeout(30);
        registerMimeMappings(ctx);

        // Register Weld CDI before Jakarta Faces so BeanManager is available to Mojarra.
        ctx.addServletContainerInitializer(new EnhancedListener(), Collections.emptySet());
        ctx.addServletContainerInitializer(new FacesInitializer(), Collections.emptySet());

        var defaultServlet = Tomcat.addServlet(ctx, "default", new DefaultServlet());
        defaultServlet.setLoadOnStartup(1);
        ctx.addServletMappingDecoded("/", "default");

        var facesServlet = Tomcat.addServlet(ctx, "Faces Servlet", "jakarta.faces.webapp.FacesServlet");
        facesServlet.setLoadOnStartup(1);
        ctx.addServletMappingDecoded("*.xhtml", "Faces Servlet");

        tomcat.start();
        System.out.println("SN - Save Notes started on port " + port);
        tomcat.getServer().await();
    }

    private static void registerMimeMappings(Context ctx) {
        ctx.addMimeMapping("css", "text/css");
        ctx.addMimeMapping("js", "application/javascript");
        ctx.addMimeMapping("html", "text/html");
        ctx.addMimeMapping("xhtml", "application/xhtml+xml");
        ctx.addMimeMapping("jpg", "image/jpeg");
        ctx.addMimeMapping("jpeg", "image/jpeg");
        ctx.addMimeMapping("png", "image/png");
        ctx.addMimeMapping("webp", "image/webp");
        ctx.addMimeMapping("svg", "image/svg+xml");
        ctx.addMimeMapping("ico", "image/x-icon");
    }

    private static int resolvePort(String[] args) {
        for (int i = 0; i < args.length - 1; i++) {
            if ("--port".equals(args[i])) {
                return Integer.parseInt(args[i + 1]);
            }
        }
        String envPort = System.getenv("PORT");
        if (envPort != null && !envPort.isBlank()) {
            return Integer.parseInt(envPort.trim());
        }
        return 5000;
    }

    private static Path resolveWebAppDirectory() throws IOException {
        Path tempDir = Files.createTempDirectory("sn-webapp-");
        tempDir.toFile().deleteOnExit();

        String classpath = System.getProperty("java.class.path", "");
        File cpFile = new File(classpath);
        if (cpFile.isFile() && classpath.endsWith(".jar")) {
            extractWebappFromJar(cpFile, tempDir);
            return tempDir;
        }

        Path localWebapp = Paths.get("src", "main", "webapp");
        if (Files.isDirectory(localWebapp)) {
            return localWebapp.toAbsolutePath();
        }
        throw new IllegalStateException("Could not locate webapp resources");
    }

    private static void extractWebappFromJar(File jarFile, Path destDir) throws IOException {
        try (ZipInputStream zis = new ZipInputStream(new FileInputStream(jarFile))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                String name = entry.getName();
                if (entry.isDirectory()) {
                    continue;
                }
                Path target = null;
                if (name.startsWith(WEBAPP_PREFIX)) {
                    String relative = name.substring(WEBAPP_PREFIX.length());
                    target = destDir.resolve(relative).normalize();
                } else if (name.startsWith(APP_CLASSES_PREFIX)) {
                    String relative = name.substring("BOOT-INF/classes/".length());
                    target = destDir.resolve("WEB-INF/classes").resolve(relative).normalize();
                } else {
                    continue;
                }
                if (!target.startsWith(destDir)) {
                    throw new IOException("Blocked zip slip entry: " + name);
                }
                Files.createDirectories(target.getParent());
                Files.copy(zis, target, StandardCopyOption.REPLACE_EXISTING);
                zis.closeEntry();
            }
        }
    }
}
