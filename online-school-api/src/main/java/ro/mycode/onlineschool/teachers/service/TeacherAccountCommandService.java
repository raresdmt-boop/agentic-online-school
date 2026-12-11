package ro.mycode.onlineschool.teachers.service;

import java.util.Optional;
import ro.mycode.onlineschool.teachers.model.Teacher;
import ro.mycode.onlineschool.users.model.CurrentUser;

public interface TeacherAccountCommandService {

    /**
     * Finds the Teacher record of the calling account: by {@code account_id} = token {@code sub}, else by the
     * email of the token (case-insensitive) on a record with no account yet, which then stores the {@code sub}.
     * Empty when the account has no record.
     */
    Optional<Teacher> findOrLinkTeacher(CurrentUser user);
}
