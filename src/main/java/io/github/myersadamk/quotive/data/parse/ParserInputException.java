package io.github.myersadamk.quotive.data.parse;
/**
 * Exception thrown when parser input fails to parse.
 * Can be used for any file type by specifying the file extension.
 */
public class ParserInputException extends RuntimeException {
    private final String fileExtension;

    public ParserInputException(String message, String fileExtension) {
        super(message);
        this.fileExtension = fileExtension;
    }

    public ParserInputException(String message, String fileExtension, Throwable cause) {
        super(message, cause);
        this.fileExtension = fileExtension;
    }

    public String getFileExtension() {
        return fileExtension;
    }

    @Override
    public String getMessage() {
        return String.format("[%s] %s", fileExtension, super.getMessage());
    }
}
