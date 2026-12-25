package bear.resource;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

/** A class of which a method would never be asked is found before the first request. */
class HandlerTest {
    abstract static class Base {
        Resource<Void> onGet() {
            return Resource.empty();
        }
    }

    @ResourceUri("app://self/inheriting")
    static class Inheriting extends Base {
    }

    @ResourceUri("app://self/half")
    static class Half extends Base {
        Resource<Void> onPut() {
            return Resource.empty();
        }
    }

    interface Readable {
        default Resource<Void> onGet() {
            return Resource.empty();
        }
    }

    @ResourceUri("app://self/readable")
    static class ByInterface implements Readable {
    }

    @ResourceUri("app://self/overriding")
    static class Overriding extends Base {
        @Override
        Resource<Void> onGet() {
            return super.onGet();
        }
    }

    @ResourceUri("app://self/misspelt")
    static class Misspelt {
        Resource<Void> onget() {
            return Resource.empty();
        }
    }

    @Test
    void aMethodOfAParentIsRefused() {
        for (var type : new Class<?>[] {Inheriting.class, Half.class, ByInterface.class}) {
            assertThatThrownBy(() -> new ResourceRegistry().register(type, () -> type)).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining(type.getName()).hasMessageContaining("inherits onGet()");
        }

        new ResourceRegistry().register(Overriding.class, Overriding::new);
    }

    @Test
    void aClassWithoutAMethodIsRefused() {
        assertThatThrownBy(() -> new ResourceRegistry().register(Misspelt.class, Misspelt::new)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(Misspelt.class.getName()).hasMessageContaining("onGet").hasMessageContaining("[onget]");
    }
}
