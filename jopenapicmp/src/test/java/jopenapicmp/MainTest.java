package jopenapicmp;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.nio.file.Paths;

class MainTest {

    @Test
    public void successful() {
        Exception exception = Assertions.catchException(() -> Main.main(new String[]{
                "-o", Paths.get(System.getProperty("user.dir"), "src", "test", "resources", "old_3.0.0.yaml").toString(),
                "-n", Paths.get(System.getProperty("user.dir"), "src", "test", "resources", "new_3.0.0.yaml").toString()
        }));

        Assertions.assertThat(exception).isNull();
    }

    @Test
    public void missingArgs() {
        Exception exception = Assertions.catchException(() -> Main.main(new String[]{}));

        Assertions.assertThat(exception).isNull();
    }

    @Test
    public void argsIsNull() {
        Exception exception = Assertions.catchException(() -> Main.main(null));

        Assertions.assertThat(exception).isNull();
    }

    @Test
    public void htmlFile(@TempDir Path tempDir) {
        Path htmlFile = tempDir.resolve("report.html");
        String resources = Paths.get(System.getProperty("user.dir"), "src", "test", "resources").toString();

        Main.main(new String[]{"-o", Paths.get(resources, "openapi_old.yaml").toString(),
                "-n", Paths.get(resources, "openapi_new.yaml").toString(), "--html-file", htmlFile.toString()});

        Assertions.assertThat(htmlFile).content().contains("jopenapicmp-Report", "GET-pets");
    }
}
