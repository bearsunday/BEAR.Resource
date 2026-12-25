package bear.resource.cache;

import bear.resource.AppUri;
import bear.resource.LinkStep;
import bear.resource.Method;
import bear.resource.ResourceClient;
import bear.resource.ResourceObserver;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Lets the client of the application tell a state that is being read what it reads for it on another thread or with a loader. */
final class ReadingOptions implements BeanPostProcessor {
    private final ObjectProvider<ResourceCache> caches;

    ReadingOptions(ObjectProvider<ResourceCache> caches) {
        this.caches = caches;
    }

    @Override
    public Object postProcessAfterInitialization(Object bean, String name) {
        return bean instanceof ResourceClient.Options options
                ? new ResourceClient.Options(options.policy(), options.converter(), new Loads(options.observer(), caches), options.trees(),
                        Reading.carriedBy(options.embeds()))
                : bean;
    }

    /** Tells what is not a kept resource, which would tell by itself: one that is requested, or stood in for by a loader. */
    private record Loads(ResourceObserver observer, ObjectProvider<ResourceCache> caches) implements ResourceObserver {
        @Override
        public Scope linkRequest(Method method, AppUri uri, List<LinkStep> links) {
            return observer.linkRequest(method, uri, links);
        }

        @Override
        public Scope resourceRequest(Method method, AppUri uri) {
            var reading = Reading.current();
            if (reading != null && method == Method.GET && !caches.getObject().keeps(uri.base())) {
                dependOn(uri, reading);
            }

            return observer.resourceRequest(method, uri);
        }

        @Override
        public void loaderRequest(List<AppUri> uris) {
            observer.loaderRequest(uris);
            var reading = Reading.current();
            if (reading != null) {
                uris.forEach(uri -> dependOn(uri, reading));
            }
        }

        private void dependOn(AppUri uri, Reading reading) {
            var cache = caches.getObject();
            if (!cache.keeps(uri.base()) && !reading.declares(uri.base())) {
                reading.hasReadUnpurged(uri.base());

                return;
            }

            // As when a kept resource is read in a transaction
            if (TransactionSynchronizationManager.isActualTransactionActive()) {
                reading.cannotShare();

                return;
            }

            try {
                reading.dependOn(cache.versions(cache.tagsOfState(uri.base(), uri.query())));
            } catch (RuntimeException e) {
                // A value the resource does not take: the loader says what is wrong with it, if it is
                reading.cannotShare();
            }
        }
    }
}
