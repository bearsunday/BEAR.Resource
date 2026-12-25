package bear.resource;

import java.util.Locale;

/** The uniform interface: a resource answers each method with a Java method named {@code onGet}, {@code onPost}... */
public enum Method {
    GET, POST, PUT, PATCH, DELETE;

    /** The Java method that answers this method, such as {@code onGet}. */
    public String handlerName() {
        return "on" + name().charAt(0) + name().substring(1).toLowerCase(Locale.ROOT);
    }
}
