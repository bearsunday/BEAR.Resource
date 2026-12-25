package sales.domain;

import bear.mediaquery.DbQuery;

public interface ImportFileCommand {
    @DbQuery("import_file_add")
    void add(String importId, String salesFile);

    @DbQuery("import_file_delete")
    void delete(String importId);

    /** Deletes the files of the finished imports. */
    @DbQuery("import_file_purge_finished")
    void purgeFinished();
}
