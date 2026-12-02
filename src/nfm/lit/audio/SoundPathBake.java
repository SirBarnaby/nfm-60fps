package nfm.lit.audio;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Bakes a stage's sound paths in a process of its own, for
 * {@link SteamAcoustics}: the game writes the stage's shape to a file and
 * starts this class with the private runtime; it bakes at below-normal
 * priority and keeps the paths in {@code cache\sound-paths}, which the game
 * then loads. The game stops a bake by ending this process, which is always
 * safe: stopping one inside the game through Steam Audio
 * ({@code iplPathBakerCancelBake}) left the baker's worker threads running
 * over a job list already let go of, and crashed the game twice as a race
 * started (owner's PC, 2026-12-02).
 * <p>
 * {@code SoundPathBake <stage file> <paths file>}: exit 0 when the paths
 * file was written, 1 for a wrong call, 2 when Steam Audio would not start
 * or bake.
 */
public final class SoundPathBake {

    private static final int BELOW_NORMAL_PRIORITY_CLASS = 0x4000;

    private SoundPathBake() {
    }

    public static void main(String[] args) {
        if (args.length != 2) {
            System.err.println("usage: SoundPathBake <stage file> <paths file>");
            System.exit(1);
        }
        belowNormal();
        int code;
        try {
            SteamAcoustics.Stage stage = readStage(Path.of(args[0]));
            SteamAcoustics.bakeProcess = true;
            SteamAcoustics acoustics = SteamAcoustics.open(1, false);
            code = acoustics != null && acoustics.bakeHere(stage, Path.of(args[1])) ? 0 : 2;
        } catch (IOException | RuntimeException ex) {
            System.err.println("SoundPathBake: " + ex);
            code = 2;
        }
        System.exit(code);
    }

    /**
     * Starts a bake of the stage in {@code stageFile} into {@code out}: the
     * running Java runtime (the game's private one), the game's own classes,
     * the same Steam Audio library, in the game's folder.
     */
    static Process start(Path stageFile, Path out) throws IOException {
        Path bin = Path.of(System.getProperty("java.home"), "bin");
        Path java = bin.resolve("javaw.exe");
        if (!Files.isRegularFile(java)) {
            java = bin.resolve("java.exe");
        }
        if (!Files.isRegularFile(java)) {
            java = bin.resolve("java");
        }
        List<String> command = new ArrayList<>();
        command.add(java.toString());
        command.add("--enable-native-access=ALL-UNNAMED");
        command.add("-Xmx256m");
        command.add("-XX:+UseSerialGC");
        command.add("-XX:TieredStopAtLevel=1");
        String dll = System.getProperty("nfm.steamaudio");
        if (dll != null) {
            command.add("-Dnfm.steamaudio=" + Path.of(dll).toAbsolutePath());
        }
        command.add("-cp");
        command.add(System.getProperty("java.class.path"));
        command.add(SoundPathBake.class.getName());
        command.add(stageFile.toString());
        command.add(out.toString());
        ProcessBuilder builder = new ProcessBuilder(command);
        builder.directory(new File(".").getAbsoluteFile());
        builder.redirectErrorStream(true);
        builder.redirectOutput(ProcessBuilder.Redirect.DISCARD);
        return builder.start();
    }

    /** Writes the stage's shape for a bake process: its vertices, triangles and their kinds, gzipped. */
    static void writeStage(SteamAcoustics.Stage stage, Path file) throws IOException {
        Path part = file.resolveSibling(file.getFileName() + ".part");
        try (DataOutputStream out = new DataOutputStream(new GZIPOutputStream(Files.newOutputStream(part), 1 << 16))) {
            out.writeInt(stage.vertices().length);
            for (float v : stage.vertices()) {
                out.writeFloat(v);
            }
            out.writeInt(stage.triangles().length);
            for (int t : stage.triangles()) {
                out.writeInt(t);
            }
            out.writeInt(stage.kinds().length);
            out.write(stage.kinds());
        }
        Files.move(part, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    static SteamAcoustics.Stage readStage(Path file) throws IOException {
        try (DataInputStream in = new DataInputStream(new GZIPInputStream(Files.newInputStream(file), 1 << 16))) {
            float[] vertices = new float[in.readInt()];
            for (int i = 0; i < vertices.length; i++) {
                vertices[i] = in.readFloat();
            }
            int[] triangles = new int[in.readInt()];
            for (int i = 0; i < triangles.length; i++) {
                triangles[i] = in.readInt();
            }
            byte[] kinds = new byte[in.readInt()];
            in.readFully(kinds);
            return new SteamAcoustics.Stage(vertices, triangles, kinds);
        }
    }

    /** On Windows, this whole process at below-normal priority, its Steam Audio workers too, so a game beside it keeps its frames. */
    private static void belowNormal() {
        if (!System.getProperty("os.name", "").startsWith("Windows")) {
            return;
        }
        try {
            SymbolLookup kernel32 = SymbolLookup.libraryLookup("kernel32", Arena.global());
            Linker linker = Linker.nativeLinker();
            MethodHandle current = linker.downcallHandle(kernel32.findOrThrow("GetCurrentProcess"),
                    FunctionDescriptor.of(ValueLayout.ADDRESS));
            MethodHandle setPriority = linker.downcallHandle(kernel32.findOrThrow("SetPriorityClass"),
                    FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
            int ignored = (int) setPriority.invokeExact((MemorySegment) current.invokeExact(), BELOW_NORMAL_PRIORITY_CLASS);
        } catch (Throwable ex) {
            System.err.println("SoundPathBake: could not lower the priority: " + ex);
        }
    }
}
