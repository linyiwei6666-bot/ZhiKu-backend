package org.example.zhiku.aop;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.METHOD)  //规定注解只能放在方法上
@Retention(RetentionPolicy.RUNTIME) // 规定这个注解什么时候还存在
public @interface Log {
    String value();
}
