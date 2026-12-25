package bear.resource;

/** A file sent with a request. A resource method takes it as a parameter named as the field of the form. */
public record UploadedFile(String fileName, String mediaType, byte[] content) {
}
