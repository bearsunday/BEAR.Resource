package sales.batch;

import java.util.List;
import java.util.concurrent.locks.ReentrantLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import sales.domain.ImportCommand;
import sales.domain.ImportFileCommand;
import sales.domain.ImportQuery;

/** Imports the files that wait, in the order they were uploaded. */
@Component
public class ImportRunner {
    private static final Logger LOG = LoggerFactory.getLogger(ImportRunner.class);

    private final ImportQuery imports;
    private final ImportCommand command;
    private final ImportFileCommand files;
    private final SalesImporter importer;
    private final ImportNotice notice;
    private final ReentrantLock running = new ReentrantLock();

    ImportRunner(
            ImportQuery imports, ImportCommand command, ImportFileCommand files, SalesImporter importer, ImportNotice notice) {
        this.imports = imports;
        this.command = command;
        this.files = files;
        this.importer = importer;
        this.notice = notice;
    }

    @Scheduled(cron = "${sales.import-cron}")
    void scheduled() {
        run();
    }

    /**
     * An import that a stopped application left running starts again from its first row.
     *
     * @return the ids of the imports it finished; empty when another run is still going on
     */
    public List<String> run() {
        if (!running.tryLock()) {
            return List.of();
        }

        try {
            var finished = imports.pending().stream().filter(this::importOne).toList();
            files.purgeFinished();

            return finished;
        } finally {
            running.unlock();
        }
    }

    /** One import that fails is left for the next run, and does not stop the others. */
    private boolean importOne(String importId) {
        try {
            // Committed on its own, so that the list shows it as running.
            if (command.start(importId) == 0) {
                return false;
            }

            importer.importRows(importId);
        } catch (RuntimeException e) {
            LOG.error("The import {} failed and will be tried again", importId, e);

            return false;
        }

        try {
            notice.send(importId);
        } catch (RuntimeException e) {
            LOG.error("The notice of the import {} was not sent and will not be sent again", importId, e);
        }

        return true;
    }
}
