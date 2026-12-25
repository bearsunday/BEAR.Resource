package bear.resource.spring;

import bear.resource.Resource;

/**
 * The answer to an upload larger than {@code spring.servlet.multipart} allows, which reaches no resource. An application
 * needs this bean only to answer with more than a sentence; for a sentence and 413, {@code upload.tooLarge} in
 * {@code messages.properties} is enough.
 */
@FunctionalInterface
public interface OversizedUpload {
    /** {@link Resource#refused}, as the resource itself would have refused the file. */
    Resource<?> refuse();
}
