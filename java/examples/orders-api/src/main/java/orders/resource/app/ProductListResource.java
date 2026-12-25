package orders.resource.app;

import bear.resource.JsonSchema;
import bear.resource.Link;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import java.util.List;
import orders.domain.Product;
import orders.domain.ProductQuery;

@ResourceUri("app://self/products")
class ProductListResource {
    record ProductList(List<Product> products) {
    }

    private final ProductQuery products;

    ProductListResource(ProductQuery products) {
        this.products = products;
    }

    @Link(rel = "goEntrance", href = "app://self/")
    @JsonSchema("productList.json")
    Resource<ProductList> onGet() {
        return Resource.ok(new ProductList(products.products()));
    }
}
