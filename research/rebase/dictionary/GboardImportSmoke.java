import com.zerokeyboard.ime.tools.GboardImport;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Synthetic export and malformed-input cases for the parser shipped in the mature settings. */
public final class GboardImportSmoke {
    private static final String V1 = "# Gboard Dictionary version:1\n";
    private static final String V2 = "# Gboard Dictionary version:2\n";

    private static byte[] bytes(String value) {
        return value.getBytes(StandardCharsets.UTF_8);
    }

    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }

    private static void rejects(byte[] input, String label) throws IOException {
        try {
            GboardImport.read(new ByteArrayInputStream(input));
            throw new AssertionError(label);
        } catch (IOException expected) {
            // Rejected before any dictionary writes.
        }
    }

    private static byte[] zip(String name, byte[] text) throws IOException {
        var output = new ByteArrayOutputStream();
        try (var zip = new ZipOutputStream(output)) {
            zip.putNextEntry(new ZipEntry(name));
            zip.write(text);
            zip.closeEntry();
        }
        return output.toByteArray();
    }

    public static void main(String[] args) throws IOException {
        var source = bytes("\uFEFF" + V1
                + "br\tبكرة\tar_PS\r\n"
                + "br\tبكرة\tar-PS\n"
                + "\tZero\t\n"
                + "\tbonjour\tfr\n"
                + "\tignored\u0000word\ten\n");
        var entries = GboardImport.read(new ByteArrayInputStream(source));
        check(entries.size() == 2, "normalize locale, deduplicate and filter unsupported records");
        check(entries.get(0).word.equals("بكرة") && entries.get(0).shortcut.equals("br")
                && entries.get(0).languageTag.equals("ar-PS"), "preserve Arabic text and shortcut");
        check(entries.get(1).languageTag.isEmpty() && entries.get(1).shortcut == null,
                "preserve the all-languages record without a shortcut");
        var archive = zip("dictionary.txt", bytes(V2 + "# Format comment\n"
                + "tt\ttouch test\ten-US\t\n"));
        var english = GboardImport.read(new ByteArrayInputStream(archive));
        check(english.size() == 1 && english.get(0).word.equals("touch test")
                && english.get(0).languageTag.equals("en-US"), "read v2 archive and preserve phrase");
        rejects(zip("../dictionary.txt", source), "reject nested and traversal-style filenames");
        rejects(bytes("ordinary text\n"), "reject unknown header");
        rejects(bytes(V2 + "tt\ttouch test\ten-US\n"), "reject malformed v2 row");
        rejects(new byte[]{(byte) 0xC3, 0x28}, "reject malformed UTF-8");
        rejects(bytes(V1 + "t\ttouch\ten\n".repeat(10_001)), "enforce row limit on duplicates too");
        rejects(zip("dictionary.txt", new byte[2 * 1024 * 1024 + 1]), "bound decompressed archive bytes");
        System.out.println("PASS: 10 Gboard import format, filtering and input-limit checks");
    }
}
