package pers.clare.hisql.util;


import lombok.experimental.UtilityClass;
import pers.clare.hisql.exception.HiSqlException;
import pers.clare.hisql.support.RepositoryMethod;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

@UtilityClass
public class ExceptionUtil {

    public static <T extends Throwable> T addRepositoryMethod(RepositoryMethod repositoryMethod, Class<?> proxyType, T failure) {
        Throwable cause = failure instanceof InvocationTargetException invocation ? invocation.getTargetException() : failure;
        if (cause instanceof HiSqlException sqlFailure) {
            sqlFailure.withRepositoryMethod(repositoryMethod);
        }

        StackTraceElement[] trace = cause.getStackTrace();
        if (trace.length == 0) return failure;

        String methodName = repositoryMethod.method().getName();
        StackTraceElement repositoryFrame = new StackTraceElement(repositoryMethod.repositoryInterface().getName(),
                methodName, null, -1);
        int index = repositoryFrameIndex(trace, proxyType, methodName);
        if (index == trace.length || !repositoryFrame.equals(trace[index])) {
            List<StackTraceElement> frames = new ArrayList<>(Arrays.asList(trace));
            frames.add(index, repositoryFrame);
            cause.setStackTrace(frames.toArray(StackTraceElement[]::new));
        }
        return failure;
    }

    private static int repositoryFrameIndex(StackTraceElement[] trace, Class<?> proxyType, String methodName) {
        if (proxyType == null) return 0;
        for (int index = 0; index < trace.length; index++) {
            StackTraceElement frame = trace[index];
            if (proxyType.getName().equals(frame.getClassName()) && methodName.equals(frame.getMethodName())) {
                return index + 1;
            }
        }
        return 0;
    }

    public static <T extends Throwable> T insertBefore(Method method, T throwable) {
        return insertBefore(method, throwable, className -> className.contains(".hisql."));
    }

    public static <T extends Throwable> T insertBefore(Method method, T throwable, Predicate<String> insertPackageCondition) {
        StackTraceElement[] stackTraces = throwable.getStackTrace();
        List<StackTraceElement> newStackTraces = new ArrayList<>(stackTraces.length + 1);
        for (StackTraceElement stackTrace : stackTraces) {
            newStackTraces.add(stackTrace);
            if (stackTrace.getClassName().contains("$Proxy")) {
                newStackTraces.add(build(method));
            }
        }
        throwable.setStackTrace(newStackTraces.toArray(new StackTraceElement[0]));
        return throwable;
    }

    public static StackTraceElement build(Method method) {
        Class<?> clazz = method.getDeclaringClass();
        return new StackTraceElement(
                clazz.getName()
                , method.getName()
                , String.format("%s.java", clazz.getSimpleName())
                , 0
        );
    }
}
