package street.domain;

import static java.util.Comparator.comparing;
import static java.util.Comparator.reverseOrder;

import bear.mediaquery.Pages;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import street.domain.SampleRows.Link;

/**
 * The three tables in memory: what the SQL does, one statement at a time, but nothing is rolled back.
 *
 * <p>One class for each pair of a query and a command, because their methods have the same names.
 */
@Component
@Profile("fake")
class FakeDb implements SampleData {
    private final Map<Integer, Shop> shops = new TreeMap<>();
    private final Map<String, Notice> notices = new LinkedHashMap<>();
    private final Set<Link> links = new LinkedHashSet<>();

    FakeDb() {
        reset();
    }

    @Override
    public final synchronized void reset() {
        shops.clear();
        notices.clear();
        links.clear();
        SampleRows.shops().forEach(shop -> shops.put(shop.shopId(), shop));
        SampleRows.notices().forEach(notice -> notices.put(notice.noticeId(), notice));
        links.addAll(SampleRows.links());
    }

    private Stream<Notice> newestFirst() {
        return notices.values().stream().sorted(comparing(Notice::postedAt, reverseOrder()).thenComparing(Notice::noticeId));
    }

    private void unlink(String noticeId) {
        links.removeIf(link -> link.noticeId().equals(noticeId));
    }

    @Component
    @Profile("fake")
    static class Shops implements ShopQuery {
        private final FakeDb db;

        Shops(FakeDb db) {
            this.db = db;
        }

        @Override
        public Optional<Shop> item(int shopId) {
            synchronized (db) {
                return Optional.ofNullable(db.shops.get(shopId));
            }
        }

        @Override
        public List<Shop> list() {
            synchronized (db) {
                return List.copyOf(db.shops.values());
            }
        }
    }

    @Component
    @Profile("fake")
    static class Notices implements NoticeQuery, NoticeCommand {
        private final FakeDb db;

        Notices(FakeDb db) {
            this.db = db;
        }

        @Override
        public Optional<Notice> item(String noticeId) {
            synchronized (db) {
                return Optional.ofNullable(db.notices.get(noticeId));
            }
        }

        @Override
        public Pages<Notice> list() {
            synchronized (db) {
                return Pages.of(db.newestFirst().toList(), PER_PAGE);
            }
        }

        @Override
        public List<Notice> latest(int limit) {
            synchronized (db) {
                return db.newestFirst().limit(limit).toList();
            }
        }

        @Override
        public Pages<Notice> listByShop(int shopId) {
            synchronized (db) {
                return Pages.of(db.newestFirst().filter(notice -> db.links.contains(new Link(notice.noticeId(), shopId))).toList(), PER_PAGE);
            }
        }

        @Override
        public void add(String noticeId, String title, String body, Instant postedAt) {
            synchronized (db) {
                // The column holds no fraction of a second.
                db.notices.put(noticeId, new Notice(noticeId, title, body, postedAt.truncatedTo(ChronoUnit.SECONDS)));
            }
        }

        @Override
        public int update(String noticeId, String title, String body) {
            synchronized (db) {
                var updated = db.notices.computeIfPresent(noticeId, (id, notice) -> new Notice(id, title, body, notice.postedAt()));

                return updated == null ? 0 : 1;
            }
        }

        @Override
        public void delete(String noticeId) {
            synchronized (db) {
                db.unlink(noticeId);
                db.notices.remove(noticeId);
            }
        }
    }

    @Component
    @Profile("fake")
    static class NoticeShops implements NoticeShopQuery, NoticeShopCommand {
        private final FakeDb db;

        NoticeShops(FakeDb db) {
            this.db = db;
        }

        @Override
        public List<NoticeShop> list(List<String> noticeIds) {
            synchronized (db) {
                return db.links.stream()
                        .filter(link -> noticeIds.contains(link.noticeId()))
                        .sorted(comparing(Link::shopId).thenComparing(Link::noticeId))
                        .map(link -> new NoticeShop(link.noticeId(), link.shopId(), db.shops.get(link.shopId()).shopName()))
                        .toList();
            }
        }

        @Override
        public List<String> noticeIdsOf(int shopId) {
            synchronized (db) {
                return db.links.stream().filter(link -> link.shopId() == shopId).map(Link::noticeId).sorted().toList();
            }
        }

        @Override
        public void clear(String noticeId) {
            synchronized (db) {
                db.unlink(noticeId);
            }
        }

        @Override
        public void link(String noticeId, int shopId) {
            synchronized (db) {
                if (!db.notices.containsKey(noticeId) || !db.shops.containsKey(shopId) || !db.links.add(new Link(noticeId, shopId))) {
                    throw new IllegalStateException("The keys of notice_shops refuse " + noticeId + " and " + shopId);
                }
            }
        }
    }
}
