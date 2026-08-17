package com.example.appbuilder.compiler;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

public final class OnDeviceBuildPipeline {
    private final File projectDir;
    private final File androidJar;
    private final File aapt2;
    private final File ecjJar;
    private final File d8Jar;
    private final File apksignerJar;

    public OnDeviceBuildPipeline(File projectDir, File androidJar, File aapt2, File ecjJar, File d8Jar, File apksignerJar) {
        this.projectDir = projectDir;
        this.androidJar = androidJar;
        this.aapt2 = aapt2;
        this.ecjJar = ecjJar;
        this.d8Jar = d8Jar;
        this.apksignerJar = apksignerJar;
    }

    public File build(GeneratedProject generated, File unsignedApk, File signedApk, File keystore, String alias, String storePass, String keyPass) throws IOException, InterruptedException {
        writeGeneratedFiles(generated);
        File compiledRes = mkdir("build/compiled-res");
        File javaOut = mkdir("build/generated-sources");
        File classesOut = mkdir("build/classes");
        File dexOut = mkdir("build/dex");

        run(aapt2.getAbsolutePath(), "compile", "--dir", file("src/main/res").getAbsolutePath(), "-o", compiledRes.getAbsolutePath());
        run(linkCommand(compiledRes, javaOut, unsignedApk, true));
        run("dalvikvm", "-cp", ecjJar.getAbsolutePath(), "org.eclipse.jdt.internal.compiler.batch.Main", "-1.8", "-bootclasspath", androidJar.getAbsolutePath(), "-d", classesOut.getAbsolutePath(), file("src/main/java").getAbsolutePath(), javaOut.getAbsolutePath());
        run("dalvikvm", "-cp", d8Jar.getAbsolutePath(), "com.android.tools.r8.D8", "--lib", androidJar.getAbsolutePath(), "--output", dexOut.getAbsolutePath(), classesOut.getAbsolutePath());
        run(linkCommand(compiledRes, null, unsignedApk, false));
        ZipEditor.addDirectory(unsignedApk, dexOut, "");
        run("dalvikvm", "-cp", apksignerJar.getAbsolutePath(), "com.android.apksigner.ApkSignerTool", "sign", "--ks", keystore.getAbsolutePath(), "--ks-key-alias", alias, "--ks-pass", "pass:" + storePass, "--key-pass", "pass:" + keyPass, "--v1-signing-enabled", "true", "--v2-signing-enabled", "true", "--v3-signing-enabled", "true", "--out", signedApk.getAbsolutePath(), unsignedApk.getAbsolutePath());
        return signedApk;
    }

    private void writeGeneratedFiles(GeneratedProject generated) throws IOException {
        for (Map.Entry<String, String> entry : generated.files().entrySet()) {
            File out = file(entry.getKey());
            Files.createDirectories(out.toPath().getParent());
            Files.writeString(out.toPath(), entry.getValue());
        }
    }

    private File mkdir(String relative) throws IOException {
        File dir = file(relative);
        Files.createDirectories(dir.toPath());
        return dir;
    }

    private File file(String relative) {
        return new File(projectDir, relative);
    }

    private String[] linkCommand(File compiledRes, File javaOut, File outputApk, boolean emitRJava) throws IOException {
        List<String> cmd = new ArrayList<>();
        cmd.add(aapt2.getAbsolutePath());
        cmd.add("link");
        cmd.add("-I");
        cmd.add(androidJar.getAbsolutePath());
        cmd.add("--manifest");
        cmd.add(file("src/main/AndroidManifest.xml").getAbsolutePath());
        if (emitRJava) {
            cmd.add("--java");
            cmd.add(javaOut.getAbsolutePath());
        }
        cmd.add("-o");
        cmd.add(outputApk.getAbsolutePath());
        File[] flats = compiledRes.listFiles((dir, name) -> name.endsWith(".flat"));
        if (flats == null || flats.length == 0) throw new IOException("AAPT2 produced no .flat resources in " + compiledRes);
        for (File flat : flats) cmd.add(flat.getAbsolutePath());
        return cmd.toArray(new String[0]);
    }

    private void run(String... command) throws IOException, InterruptedException {
        List<String> cmd = new ArrayList<>();
        for (String part : command) cmd.add(part);
        Process p = new ProcessBuilder(cmd).directory(projectDir).redirectErrorStream(true).start();
        String output = new String(p.getInputStream().readAllBytes());
        int code = p.waitFor();
        if (code != 0) throw new IOException("Command failed (" + code + "): " + String.join(" ", cmd) + "\n" + output);
    }

    static final class ZipEditor {
        static void addDirectory(File apk, File sourceDir, String prefix) throws IOException {
            File tmp = new File(apk.getParentFile(), apk.getName() + ".tmp");
            try (ZipFile in = new ZipFile(apk); ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(tmp.toPath()))) {
                Enumeration<? extends ZipEntry> entries = in.entries();
                while (entries.hasMoreElements()) {
                    ZipEntry entry = entries.nextElement();
                    if (entry.getName().startsWith("META-INF/")) continue;
                    out.putNextEntry(new ZipEntry(entry.getName()));
                    in.getInputStream(entry).transferTo(out);
                    out.closeEntry();
                }
                addFiles(out, sourceDir, prefix);
            }
            Files.move(tmp.toPath(), apk.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }

        private static void addFiles(ZipOutputStream out, File file, String prefix) throws IOException {
            if (file.isDirectory()) {
                File[] children = file.listFiles();
                if (children == null) return;
                for (File child : children) addFiles(out, child, prefix + child.getName() + (child.isDirectory() ? "/" : ""));
                return;
            }
            out.putNextEntry(new ZipEntry(prefix));
            Files.copy(file.toPath(), out);
            out.closeEntry();
        }
    }
}
