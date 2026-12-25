package bear.resource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Parameters that are a list of records, as a table in a form is. */
class RowsTest {
    record Guest(String name, @Nullable LocalDate bornOn, @Default({}) List<String> allergies) {
        Guest {
            if (name.equals("nobody")) {
                throw new IllegalArgumentException("Nobody is no guest");
            }
        }
    }

    record Party(@Default({}) List<String> dishes, @Default({}) List<Guest> guests) {
    }

    @ResourceUri("app://self/party")
    static class PartyResource {
        @Link(rel = "again", href = "app://self/party{?dishes*,guests*}")
        @Link(rel = "invite", href = "app://self/guests{?guests*}", method = Method.POST)
        Resource<Party> onGet(Party party) {
            return Resource.ok(party);
        }
    }

    @ResourceUri("app://self/guests")
    static class GuestsResource {
        Resource<List<Guest>> onPost(List<Guest> guests) {
            return Resource.ok(guests);
        }
    }

    @ResourceUri("page://self/party")
    static class PartyPage {
        @Embed(rel = Embed.SELF, src = "app://self/party{?dishes*,guests*}")
        Resource<Void> onGet(@Default({}) List<String> dishes, @Default({}) List<Guest> guests) {
            return Resource.empty();
        }
    }

    private static final Party PARTY = new Party(List.of("soup", "rice"),
            List.of(new Guest("Ann", LocalDate.of(2001, 2, 3), List.of("egg", "nut")), new Guest("Bob & Co", null, List.of())));
    private static final String QUERY = "?dishes[0]=soup&dishes[1]=rice&guests[0][name]=Ann&guests[0][bornOn]=2001-02-03"
            + "&guests[0][allergies][]=egg&guests[0][allergies][]=nut&guests[1][name]=Bob+%26+Co";

    private final ResourceClient client;

    RowsTest() {
        var registry = new ResourceRegistry();
        registry.register(PartyResource.class, PartyResource::new);
        registry.register(PartyPage.class, PartyPage::new);
        registry.register(GuestsResource.class, GuestsResource::new);
        registry.verifyLinks();
        client = new ResourceClient(registry, ResourceClient.Options.of(new JdkConverter()));
    }

    @Test
    void theNamesOfAFormWithRowsAreAListOfRecords() {
        assertThat(client.get("app://self/party" + QUERY).content()).isEqualTo(PARTY);
        assertThat(client.get("app://self/party").content()).isEqualTo(new Party(List.of(), List.of()));
    }

    /** The numbers tell only which fields are of one row: a script that removes a row leaves a hole. */
    @Test
    void theRowsAreInTheOrderTheyWereSent() {
        assertThat(client.get("app://self/party?guests[7][name]=b&guests[3][name]=a&guests[7][allergies]=egg").content())
                .isEqualTo(new Party(List.of(), List.of(new Guest("b", null, List.of("egg")), new Guest("a", null, List.of()))));
    }

    @Test
    void aUriOfRowsReadsAsItWasWritten() {
        var uri = AppUri.parse("app://self/party").withQuery(Map.of("guests", PARTY.guests()));

        assertThat(uri).hasToString("app://self/party?guests%5B0%5D%5Bname%5D=Ann&guests%5B0%5D%5BbornOn%5D=2001-02-03"
                + "&guests%5B0%5D%5Ballergies%5D=egg&guests%5B0%5D%5Ballergies%5D=nut&guests%5B1%5D%5Bname%5D=Bob+%26+Co");
        assertThat(((Party) client.get(uri.toString()).content()).guests()).isEqualTo(PARTY.guests());
    }

    @Test
    void aProgramAnEmbedAndALinkPassTheRowsOn() {
        assertThat(client.request(Method.GET, "app://self/party", Map.of("dishes", PARTY.dishes(), "guests", PARTY.guests())).content()).isEqualTo(PARTY);
        assertThat(client.get("page://self/party" + QUERY).content()).isEqualTo(PARTY);
        assertThat(client.get("app://self/party" + QUERY + "#link=self:again").content()).isEqualTo(PARTY);
        assertThat(client.follow(client.get("app://self/party" + QUERY), "invite").content()).isEqualTo(PARTY.guests());
    }

    /** As Spring MVC and Thymeleaf write the names of a form. */
    @Test
    void aDotNamesAColumnAsBracketsDo() {
        var dotted = "?dishes[0]=soup&dishes[1]=rice&guests[0].name=Ann&guests[0].bornOn=2001-02-03"
                + "&guests[0].allergies=egg&guests[0][allergies][1]=nut&guests[1].name=Bob+%26+Co";

        assertThat(client.get("app://self/party" + dotted).content()).isEqualTo(PARTY);
        assertThat(client.get("page://self/party" + dotted).content()).isEqualTo(PARTY);
        assertThat(client.get("app://self/party" + dotted + "#link=self:again").content()).isEqualTo(PARTY);
        assertThat(client.request(Method.GET, "app://self/party", Map.of("guests[0].name", "Ann", "dishes", "soup")).content())
                .isEqualTo(new Party(List.of("soup"), List.of(new Guest("Ann", null, List.of()))));
        assertThat(AppUri.parse("app://self/party?guests[0].name=Ann")).hasToString("app://self/party?guests%5B0%5D%5Bname%5D=Ann");
        assertThat(AppUri.parse("app://self/tree?branches[0].branches[1].name=b"))
                .isEqualTo(AppUri.parse("app://self/tree?branches[0][branches][1][name]=b"));
    }

    /** Or what was written would be gone, without a word. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "guests[0]name | guests | guests[0][name]", "guests[a][name] | guests | guests[0][name]", "guests[-1][name] | guests | guests[0][name]",
            "guests.0.name | guests | guests[0][name]", "guests[0 | guests | guests[0][name]", "dishes[a] | dishes | dishes[0]",
            "guests[0][allergies][x] | guests.0.allergies | allergies[0]"})
    void aNameThatIsAlmostThatOfAListIsRefused(String name, String field, String right) {
        assertThatThrownBy(() -> client.get("app://self/party?guests[0][name]=Ann&" + name + "=x")).isInstanceOfSatisfying(ResourceException.class, e -> {
            assertThat(e.code()).isEqualTo(400);
            assertThat(e.errors()).extracting(InputError::field, InputError::type).containsExactly(tuple(field, "invalid"));
            assertThat(e).hasMessageContaining(right);
        });
    }

    @Test
    void theNamesNoParameterHasAreLeftOut() {
        assertThat(client.get("app://self/party?dishes=soup&others[a][name]=x&guestsOf.0=x&guests.size=3&_guests=on&Guests[0]name=x").content())
                .isEqualTo(new Party(List.of("soup"), List.of()));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "guests[0][bornOn]=2001-02-03 | guests.0.name | required | The parameter guests.0.name is required",
            "guests[0][name]=a&guests[1][name]=b&guests[1][bornOn]=x | guests.1.bornOn | type | The parameter guests.1.bornOn is not a LocalDate",
            "guests[0][name]=nobody | guests.0 | invalid | Nobody is no guest",
            "guests=Ann | guests.0 | type | The parameter guests.0 is not a Guest",
            "dishes[0][name]=soup | dishes.0 | type | The parameter dishes.0 is not a String"})
    void whatDoesNotFitIsRefusedWithItsPlace(String query, String field, String type, String message) {
        assertThatThrownBy(() -> client.get("app://self/party?" + query)).isInstanceOfSatisfying(ResourceException.class, e -> {
            assertThat(e.code()).isEqualTo(400);
            assertThat(e.errors()).containsExactly(new InputError(field, type, message));
        });
    }

    /** Nothing tells which of two such fields are of one row. */
    @Test
    void aRowWithoutItsNumberIsRefused() {
        assertThatThrownBy(() -> client.get("app://self/party?guests[][name]=Ann")).isInstanceOfSatisfying(ResourceException.class, e -> {
            assertThat(e.code()).isEqualTo(400);
            assertThat(e).hasMessageContaining("guests[][name]");
        });
    }

    record Address(String city) {
    }

    record Household(String name, Address address) {
    }

    record Photo(UploadedFile file) {
    }

    record Branch(String name, @Default({}) List<Branch> branches) {
    }

    @ResourceUri("app://self/households")
    static class HouseholdsResource {
        Resource<Void> onPost(List<Household> households) {
            return Resource.empty();
        }
    }

    @ResourceUri("app://self/photos")
    static class PhotosResource {
        Resource<Void> onPost(List<Photo> photos) {
            return Resource.empty();
        }
    }

    @ResourceUri("app://self/tree")
    static class TreeResource {
        Resource<List<Branch>> onGet(List<Branch> branches) {
            return Resource.ok(branches);
        }
    }

    @Test
    void aRowThatNoFormCanFillIsRefusedAtOnce() {
        var registry = new ResourceRegistry();

        assertThatThrownBy(() -> registry.register(HouseholdsResource.class, HouseholdsResource::new))
                .hasMessageContaining("a row of households has the Address address");
        assertThatThrownBy(() -> registry.register(PhotosResource.class, PhotosResource::new))
                .hasMessageContaining("a row of photos has the UploadedFile file");
    }

    @Test
    void aRowMayHaveRows() {
        var registry = new ResourceRegistry();
        registry.register(TreeResource.class, TreeResource::new);
        var client = new ResourceClient(registry, ResourceClient.Options.of(new JdkConverter()));

        assertThat(client.get("app://self/tree?branches[0][name]=a&branches[0][branches][0][name]=b").content())
                .isEqualTo(List.of(new Branch("a", List.of(new Branch("b", List.of())))));
    }
}
