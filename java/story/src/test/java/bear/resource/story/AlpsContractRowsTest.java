package bear.resource.story;

import static bear.resource.Method.PATCH;
import static bear.resource.Method.POST;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceRegistry;
import bear.resource.ResourceUri;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Parties that can be moved from their row in the list, with the guests as rows of the form. */
class AlpsContractRowsTest {
    record Party(String place) {
    }

    record PartyList(List<Party> parties) {
    }

    record Guest(String name, int age) {
    }

    record GuestWithPhone(String name, int age, String phone) {
    }

    @ResourceUri("app://self/parties")
    static class Parties {
        @Link(rel = "goPartyList", href = "app://self/parties")
        @Link(rel = "doInvite", href = "app://self/invitations", method = POST)
        @Link(rel = "doMove", href = "app://self/party{?place}", method = PATCH)
        @Link(rel = "doRename", href = "app://self/party{?place}", method = PATCH)
        Resource<PartyList> onGet() {
            return Resource.empty();
        }
    }

    @ResourceUri("app://self/invitations")
    static class Invitations {
        Resource<Void> onPost(List<Guest> guests, String place) {
            return Resource.empty();
        }
    }

    @ResourceUri("app://self/party")
    static class PartyResource {
        Resource<Void> onPatch(String place) {
            return Resource.empty();
        }
    }

    @Test
    void theColumnsOfARowAndTheTransitionsOfARowAreThoseOfTheDesign() {
        assertThatCode(() -> contract(new Parties(), new Invitations(), new PartyResource()).verify()).doesNotThrowAnyException();
    }

    @ResourceUri("app://self/invitations")
    static class InvitationsWithPhone {
        Resource<Void> onPost(List<GuestWithPhone> guests, String place) {
            return Resource.empty();
        }
    }

    @Test
    void aColumnTheDesignDoesNotHaveIsTold() {
        assertThatThrownBy(() -> contract(new Parties(), new InvitationsWithPhone(), new PartyResource()).verify())
                .hasMessageContaining("POST app://self/invitations takes phone, and doInvite does not\n")
                .hasMessageNotContaining("takes name").hasMessageNotContaining("takes age");
    }

    @ResourceUri("app://self/parties")
    static class PartiesThatStay {
        @Link(rel = "goPartyList", href = "app://self/parties")
        @Link(rel = "doInvite", href = "app://self/invitations", method = POST)
        @Link(rel = "doRename", href = "app://self/party{?place}", method = PATCH)
        Resource<PartyList> onGet() {
            return Resource.empty();
        }
    }

    @Test
    void aTransitionOfARowIsOneOfTheStateAndIsToldWhereTheRowHasIt() {
        assertThatThrownBy(() -> contract(new PartiesThatStay(), new Invitations(), new PartyResource()).verify())
                .hasMessageContaining("PartyList has doMove, and app://self/parties does not\n      design: contract/parties/alps.json:5\n")
                .hasMessageNotContaining("parties is a state");
    }

    @ResourceUri("app://self/parties")
    static class PartiesBySchema extends Parties {
        @Override
        @Link(rel = "goPartyList", href = "app://self/parties")
        @Link(rel = "doInvite", href = "app://self/invitations", method = POST)
        @Link(rel = "doMove", href = "app://self/party{?place}", method = PATCH)
        @Link(rel = "doRename", href = "app://self/party{?place}", method = PATCH)
        @JsonSchema("partyList.json")
        Resource<PartyList> onGet() {
            return Resource.empty();
        }
    }

    @Test
    void aSchemaRefersToAFileBelowAndToAnAnchor() {
        assertThatCode(() -> contract(new PartiesBySchema(), new Invitations(), new PartyResource()).verify()).doesNotThrowAnyException();
    }

    @ResourceUri("app://self/parties")
    static class NoAnchor {
        @JsonSchema("noAnchor.json")
        @Link(rel = "goPartyList", href = "app://self/parties")
        Resource<PartyList> onGet() {
            return Resource.empty();
        }
    }

    @ResourceUri("app://self/parties")
    static class NoPointer {
        @JsonSchema("noPointer.json")
        @Link(rel = "goPartyList", href = "app://self/parties")
        Resource<PartyList> onGet() {
            return Resource.empty();
        }
    }

    @ResourceUri("app://self/parties")
    static class NoFile {
        @JsonSchema("noFile.json")
        @Link(rel = "goPartyList", href = "app://self/parties")
        Resource<PartyList> onGet() {
            return Resource.empty();
        }
    }

    @ResourceUri("app://self/parties")
    static class NoJson {
        @JsonSchema("noJson.json")
        @Link(rel = "goPartyList", href = "app://self/parties")
        Resource<PartyList> onGet() {
            return Resource.empty();
        }
    }

    @Test
    void aSchemaThatCannotBeReadIsToldWithItsPlace() {
        var dir = "contract/parties/json_schema/";
        assertThatThrownBy(() -> contract(new NoAnchor()).verify()).isInstanceOf(AssertionError.class)
                .hasMessage(dir + "noAnchor.json:2 refers to common/party.json#parties, and " + dir + "common/party.json has no such place");
        assertThatThrownBy(() -> contract(new NoPointer()).verify()).isInstanceOf(AssertionError.class)
                .hasMessage(dir + "noPointer.json:2 refers to common/party.json#/$defs/party, and " + dir + "common/party.json has no such place");
        assertThatThrownBy(() -> contract(new NoFile()).verify()).isInstanceOf(AssertionError.class)
                .hasMessage(dir + "noFile.json:2 refers to party.json, and there is no " + dir + "party.json");
        assertThatThrownBy(() -> contract(new NoJson()).verify()).isInstanceOf(AssertionError.class)
                .hasMessageStartingWith(dir + "noJson.json:2 is not JSON");
    }

    @ResourceUri("app://self/parties")
    static class Untyped {
        @SuppressWarnings("rawtypes")
        @Link(rel = "goPartyList", href = "app://self/parties")
        @Link(rel = "doInvite", href = "app://self/invitations", method = POST)
        @Link(rel = "doMove", href = "app://self/party{?place}", method = PATCH)
        @Link(rel = "doRename", href = "app://self/party{?place}", method = PATCH)
        Resource onGet() {
            return Resource.empty();
        }
    }

    @Test
    void anAnswerWithoutATypeIsToldOnce() {
        assertThatThrownBy(() -> contract(new Untyped(), new Invitations(), new PartyResource()).verify()).isInstanceOf(AssertionError.class)
                .hasMessageContaining("app://self/parties does not say what it answers: it has no @JsonSchema, and its Resource has no type")
                .hasMessageContaining("AlpsContractRowsTest$Untyped.onGet\n")
                .hasMessageNotContaining("PartyList has");
    }

    private static AlpsContract contract(Object... resources) {
        var registry = new ResourceRegistry();
        for (var resource : resources) {
            registry.register(resource.getClass(), () -> resource);
        }

        registry.verifyLinks();

        return new AlpsContract(registry, "contract/parties/alps.json", "contract/parties/json_schema/");
    }
}
