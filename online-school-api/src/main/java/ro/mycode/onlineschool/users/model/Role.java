package ro.mycode.onlineschool.users.model;

import java.util.EnumSet;
import java.util.Set;

public enum Role {
    STUDENT(EnumSet.of(Permission.ENROLLMENT_CREATE, Permission.ENROLLMENT_READ_OWN)),
    TEACHER(EnumSet.of(Permission.COURSE_WRITE_OWN, Permission.ENROLLMENT_READ_TEACHING,
            Permission.ENROLLMENT_COMPLETE_TEACHING)),
    ADMIN(EnumSet.of(Permission.COURSE_WRITE, Permission.TEACHER_WRITE, Permission.ENROLLMENT_READ_ALL));

    private final Set<Permission> permissions;

    Role(Set<Permission> permissions) {
        this.permissions = permissions;
    }

    public Set<Permission> getPermissions() {
        return permissions;
    }
}
