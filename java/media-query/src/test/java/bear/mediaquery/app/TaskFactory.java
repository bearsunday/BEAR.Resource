package bear.mediaquery.app;

import bear.mediaquery.RowFactory;

/** Not a bean: it is made with the bean it takes. */
class TaskFactory implements RowFactory<TaskFactory.Row, String> {
    record Row(int id, String title) {
    }

    private final App.Greeting greeting;

    TaskFactory(App.Greeting greeting) {
        this.greeting = greeting;
    }

    @Override
    public String create(Row row) {
        return greeting.text() + row.title();
    }
}
