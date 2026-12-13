package dev.saurabh.beacon.api;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
@RestControllerAdvice
public class ApiErrors {
    @ExceptionHandler(EntityNotFoundException.class) @ResponseStatus(HttpStatus.NOT_FOUND)
    public Map<String,String> notFound(EntityNotFoundException e){ return Map.of("error",e.getMessage()); }
    @ExceptionHandler(IllegalStateException.class) @ResponseStatus(HttpStatus.CONFLICT)
    public Map<String,String> conflict(IllegalStateException e){ return Map.of("error",e.getMessage()); }
    @ExceptionHandler(jakarta.validation.ConstraintViolationException.class) @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String,String> constraint(jakarta.validation.ConstraintViolationException e){
        return Map.of("error", e.getConstraintViolations().stream().findFirst()
            .map(v->v.getPropertyPath()+": "+v.getMessage()).orElse("Validation failed"));
    }
    @ExceptionHandler(MethodArgumentNotValidException.class) @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String,String> invalid(MethodArgumentNotValidException e){
        var f=e.getBindingResult().getFieldError();
        return Map.of("error", f==null?"Validation failed":f.getField()+": "+f.getDefaultMessage());
    }
}
