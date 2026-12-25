package bear.resource.spring;

import bear.resource.AppUri;
import bear.resource.Resource;
import bear.resource.ResourceRegistry;
import bear.resource.Response;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.source.InvalidConfigurationPropertyValueException;
import org.springframework.core.env.Environment;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.util.UriUtils;
import org.springframework.web.util.UrlPathHelper;

/**
 * Where the resources of each scheme are on HTTP, from {@code bear.resource.http.app} and {@code bear.resource.http.page}.
 *
 * @param paths by scheme, what comes before the path of a resource: {@code /api}, or nothing at the root
 */
record Places(Map<String, String> paths) {
    private static final String SETTING = "bear.resource.http";
    private static final Pattern NOT_IN_A_HEADER = Pattern.compile("[^!-~]+");

    static Places of(BearResourceProperties.Http http) {
        var paths = new LinkedHashMap<String, String>();
        add(paths, "app", http.app());
        add(paths, "page", http.page());
        if (paths.size() == 2 && paths.get("app").equals(paths.get("page"))) {
            throw new InvalidConfigurationPropertyValueException(SETTING + ".app", http.app(), "The pages are at the same place.");
        }

        return new Places(paths);
    }

    private static void add(Map<String, String> paths, String scheme, String place) {
        if (place.isBlank()) {
            return;
        }

        if (!place.matches("/|(/[\\w.~-]+)+/?")) {
            throw new InvalidConfigurationPropertyValueException(SETTING + '.' + scheme, place, "It is a path, such as / or /api.");
        }

        paths.put(scheme, place.replaceFirst("/$", ""));
    }

    /** It was one scheme, at the root. Left alone, nothing would answer, or the start would fail without a reason. */
    static void refuseTheOldSetting(Environment environment) {
        var old = environment.getProperty(SETTING);
        if (old != null) {
            throw new InvalidConfigurationPropertyValueException(SETTING, old, "Write where the resources of a scheme are: "
                    + (old.equals("app") ? SETTING + ".app=/ for the API as it was, or " + SETTING + ".app=/api beside the pages."
                            : SETTING + ".page=/ for the pages as they were."));
        }
    }

    /** The path of a resource for whoever sent the current request, with the context path of the application. */
    String href(AppUri uri) {
        return at(scheme(uri), uri.pathAndQuery());
    }

    /** A path is that of a resource of the same scheme. */
    private String location(AppUri answered, String location) {
        var encoded = encoded(location);

        return encoded.startsWith("/") && !encoded.startsWith("//") ? at(scheme(answered), encoded) : encoded;
    }

    /** With what a header cannot have as a URI writes it. The rest may be encoded already. */
    private static String encoded(String location) {
        return NOT_IN_A_HEADER.matcher(location).replaceAll(text -> UriUtils.encode(text.group(), StandardCharsets.UTF_8));
    }

    /** The headers of an answer, with the {@code Location} as a client has to request it. */
    Map<String, String> headers(Response response) {
        var resource = response.resource();
        var location = resource.location();

        return location == null ? resource.headers() : resource.withHeader(Resource.LOCATION, location(response.uri(), location)).headers();
    }

    String at(String scheme, String path) {
        var context = RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes request
                ? request.getRequest().getContextPath() : "";

        return context + paths.getOrDefault(scheme, "") + path;
    }

    /**
     * The scheme that answers a path, or null for a path that is not ours. All below {@code /api} is; at the root, where
     * other controllers may be, only what is a resource.
     */
    @Nullable String schemeOf(HttpServletRequest request, String requestUri, ResourceRegistry registry) {
        var path = UriUtils.decode(
                new UrlPathHelper().removeSemicolonContent(requestUri).substring(request.getContextPath().length()), StandardCharsets.UTF_8);

        return paths.entrySet().stream()
                .filter(place -> path.startsWith(place.getValue() + '/'))
                .max(Comparator.comparingInt(place -> place.getValue().length()))
                .filter(place -> !place.getValue().isEmpty() || isResource(place.getKey(), path, registry))
                .map(Map.Entry::getKey).orElse(null);
    }

    private static boolean isResource(String scheme, String path, ResourceRegistry registry) {
        return registry.entries().stream().map(entry -> AppUri.parse(entry.uri()))
                .anyMatch(uri -> scheme(uri).equals(scheme) && uri.path().equals(path));
    }

    static String scheme(AppUri uri) {
        return uri.base().substring(0, uri.base().indexOf("://"));
    }
}
