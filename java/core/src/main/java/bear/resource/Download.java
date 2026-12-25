package bear.resource;

/** A body that is a file: HTTP sends its bytes, for the user to save. */
public record Download(String fileName, String mediaType, byte[] content) {
}
