import org.cadixdev.mercury.Mercury;
import org.cadixdev.mercury.remapper.MercuryRemapper;
import net.fabricmc.mappingio.MappingReader;
import net.fabricmc.mappingio.tree.MemoryMappingTree;
import net.fabricmc.lorenztiny.TinyMappingsReader;
import java.nio.file.*;

/** Build-time source migration only; never runs the old mod or creates a JAR. */
public final class MigrateLegacy {
    public static void main(String[] args) throws Exception {
        Path work=Path.of(args[0]), source=Path.of(args[1]);
        var tree=new MemoryMappingTree();
        MappingReader.read(work.resolve("migration.tiny"),tree);
        var mappings=new TinyMappingsReader(tree,"old","new").read();
        var mercury=new Mercury();
        mercury.setSourceCompatibilityFromRelease(21);
        mercury.setGracefulClasspathChecks(true);
        for(String path:Files.readAllLines(work.resolve("classpath.txt"))) mercury.getClassPath().add(Path.of(path));
        mercury.getProcessors().add(MercuryRemapper.create(mappings));
        mercury.rewrite(source,work.resolve("sources"));
        System.out.println("Legacy sources migrated to "+work.resolve("sources"));
    }
}
