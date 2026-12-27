package jopenapicmp.config;

import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
public class Config {
    private String oldPath;
    private String newPath;
    /** path of the HTML report or null if no report should be written */
    private String htmlFile;

}
