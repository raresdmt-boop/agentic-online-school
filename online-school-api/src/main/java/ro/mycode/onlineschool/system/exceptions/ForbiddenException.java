package ro.mycode.onlineschool.system.exceptions;

public abstract class ForbiddenException extends RuntimeException {

    protected ForbiddenException(String message) {
        super(message);
    }
}
