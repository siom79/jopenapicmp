package jopenapicmp;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.nio.file.Paths;

class MainTest {

    @Test
    public void successful() {
        Exception exception = Assertions.catchException(() -> Main.run(new String[]{
                "-o", Paths.get(System.getProperty("user.dir"), "src", "test", "resources", "old_3.0.0.yaml").toString(),
                "-n", Paths.get(System.getProperty("user.dir"), "src", "test", "resources", "new_3.0.0.yaml").toString()
        }));

        Assertions.assertThat(exception).isNull();
    }

    @Test
    public void missingArgs() {
        Exception exception = Assertions.catchException(() -> Main.run(new String[]{}));

        Assertions.assertThat(exception).isNull();
    }

    @Test
    public void argsIsNull() {
        Exception exception = Assertions.catchException(() -> Main.run(null));

        Assertions.assertThat(exception).isNull();
    }

    @Test
    public void exitCodes(@TempDir Path tempDir) {
        String resources = Paths.get(System.getProperty("user.dir"), "src", "test", "resources").toString();
        String oldFile = Paths.get(resources, "openapi_old.yaml").toString();
        String newFile = Paths.get(resources, "openapi_new.yaml").toString();

        Assertions.assertThat(Main.run(new String[]{"-o", oldFile, "-n", newFile})).isEqualTo(Main.SUCCESS);
        Assertions.assertThat(Main.run(new String[]{"-o", oldFile, "-n", newFile, "--fail-on-incompatible"})).isEqualTo(Main.INCOMPATIBLE);
        Assertions.assertThat(Main.run(new String[]{"-o", oldFile, "-n", oldFile, "--fail-on-incompatible"})).isEqualTo(Main.SUCCESS);
        Assertions.assertThat(Main.run(new String[]{"-o", oldFile, "-n", tempDir.resolve("missing.yaml").toString()})).isEqualTo(Main.ERROR);
        Assertions.assertThat(Main.run(new String[]{"-o", oldFile, "-n", newFile, "--fail-on-incompatibel"})).isEqualTo(Main.ERROR);
        Assertions.assertThat(Main.run(new String[]{})).isEqualTo(Main.ERROR);
        Assertions.assertThat(Main.run(new String[]{"--help"})).isEqualTo(Main.SUCCESS);
    }

    @Test
    public void htmlFile(@TempDir Path tempDir) {
        Path htmlFile = tempDir.resolve("report.html");
        String resources = Paths.get(System.getProperty("user.dir"), "src", "test", "resources").toString();

        Main.run(new String[]{"-o", Paths.get(resources, "openapi_old.yaml").toString(),
                "-n", Paths.get(resources, "openapi_new.yaml").toString(), "--html-file", htmlFile.toString()});

        Assertions.assertThat(htmlFile).content().contains("jopenapicmp-Report", "GET-pets");
    }
}
