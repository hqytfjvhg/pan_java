package com.imooc.pan.web.exception;

import com.imooc.pan.core.exception.RPanBusinessException;
import com.imooc.pan.core.exception.RPanFrameworkException;
import com.imooc.pan.core.response.R;
import com.imooc.pan.core.response.ResponseCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import javax.validation.ConstraintViolation;
import javax.validation.ConstraintViolationException;
import java.io.IOException;

/**
 * @author hqy
 * @create 2023/6/13
 * 全局异常处理器
 */
@Slf4j
@RestControllerAdvice //通过切面实现的
public class WebExceptionHandler {

    @ExceptionHandler(value = RPanBusinessException.class)
    public R rPanBusinessExceptionHandler(RPanBusinessException e) {
        return R.fail(e.getCode(), e.getMessage());
    }


    @ExceptionHandler(value = MethodArgumentNotValidException.class)
    public R methodArgumentNotValidExceptionHandler(MethodArgumentNotValidException e) {
        //只需要获取到第一个参数校验不通过的error就行，因为同时传一组参数时，一旦有一个参数报错那么这组中的其他参数再进行校验也没意义了
        ObjectError objectError = e.getBindingResult().getAllErrors().stream().findFirst().get();
        return R.fail(ResponseCode.ERROR_PARAM.getCode(), objectError.getDefaultMessage());
    }

    @ExceptionHandler(value = ConstraintViolationException.class)
    public R constraintDeclarationExceptionHandler(ConstraintViolationException e) {
        ConstraintViolation<?> constraintViolation = e.getConstraintViolations().stream().findFirst().get();
        return R.fail(ResponseCode.ERROR_PARAM.getCode(), constraintViolation.getMessage());
    }

    /**
     * 使用RequestParam获取参数的时候 没有设置这个value为false,那么当没有传参数过来的时候就会抛出这个异常
     * @param e
     * @return
     */
    @ExceptionHandler(value = MissingServletRequestParameterException.class)
    public R missingServletRequestParameterExceptionHandler(MissingServletRequestParameterException e) {
        return R.fail(ResponseCode.ERROR_PARAM);
    }

    @ExceptionHandler(value = IllegalStateException.class)
    public R illegalStateExceptionHandler(IllegalStateException e) {
        return R.fail(ResponseCode.ERROR_PARAM);
    }

    /**
     * 绑定端口的时候出现问题回抛出
     * @param e
     * @return
     */
    @ExceptionHandler(value = BindException.class)
    public R bindExceptionHandler(BindException e) {
        FieldError fieldError = e.getBindingResult().getFieldErrors().stream().findFirst().get();
        return R.fail(ResponseCode.ERROR_PARAM.getCode(), fieldError.getDefaultMessage());
    }

    //自定义的定时任务执行异常
    @ExceptionHandler(value = RPanFrameworkException.class)
    public R rPanFrameworkExceptionHandler(RPanFrameworkException e) {
        return R.fail(ResponseCode.ERROR.getCode(), e.getMessage());
    }

    @ExceptionHandler(value = IOException.class)
    public R runtimeExceptionHandler(IOException e) {
        if (e.getMessage() != null && e.getMessage().contains("关闭了一个现有的连接")){
            return R.fail(ResponseCode.ERROR.getCode(), "连接超时，请刷新页面重试");
        }
        return R.fail(ResponseCode.ERROR.getCode(), e.getMessage());
    }


    @ExceptionHandler(value = RuntimeException.class)
    public R runtimeExceptionHandler(RuntimeException e) {
        log.error("未知异常：" + e.getMessage());
        return R.fail(ResponseCode.ERROR.getCode(), "未知异常，请重试 ~ ");
    }


}
