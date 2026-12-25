package bear.resource;

import java.util.List;

/** Watches the requests a client makes. The requests made to follow links come between the open and close of theirs. */
public interface ResourceObserver {
    ResourceObserver NONE = new ResourceObserver() {
        private static final Scope NOTHING = new Scope() {
            @Override
            public void close(int code) {
            }

            @Override
            public void fail(RuntimeException exception) {
            }
        };

        @Override
        public Scope linkRequest(Method method, AppUri uri, List<LinkStep> links) {
            return NOTHING;
        }

        @Override
        public Scope resourceRequest(Method method, AppUri uri) {
            return NOTHING;
        }
    };

    Scope linkRequest(Method method, AppUri uri, List<LinkStep> links);

    Scope resourceRequest(Method method, AppUri uri);

    /**
     * A {@link DataLoader} is about to read what these resources have, which are not requested.
     *
     * @param uris what the {@code href} of the link gave for the rows, each once
     */
    default void loaderRequest(List<AppUri> uris) {
    }

    /** Ends once, with the code of the response or the exception that ended it. */
    interface Scope {
        void close(int code);

        void fail(RuntimeException exception);
    }
}
