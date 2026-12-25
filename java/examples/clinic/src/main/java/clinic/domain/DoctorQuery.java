package clinic.domain;

import bear.mediaquery.DbQuery;
import java.util.List;

public interface DoctorQuery {
    /** The director first. */
    @DbQuery("doctor_list")
    List<Doctor> list();
}
