package bear.resource;

/**
 * What is wrong with one field of an input.
 *
 * @param field the name the request gives it by, {@code title}; {@code lines.0.price} inside a value; empty for the input as a whole
 * @param type {@code required}, {@code type}, or the JSON Schema keyword it breaks: {@code maxLength}, {@code pattern};
 *     {@code invalid} when the constructor of an input record refused it
 */
public record InputError(String field, String type, String message) implements java.io.Serializable {
}
