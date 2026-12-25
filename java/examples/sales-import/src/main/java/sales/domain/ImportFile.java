package sales.domain;

/** The uploaded CSV as UTF-8 text, kept until the import is finished. */
public record ImportFile(String importId, String body) {
}
