package pers.clare.hisql.support;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * Identifies the repository interface and the method selected by the proxy.
 */
public record RepositoryMethod(Class<?> repositoryInterface, Method method) {

    @Override
    public String toString() {
        String parameters = Arrays.stream(method.getParameterTypes())
                .map(Class::getTypeName)
                .collect(Collectors.joining(", "));
        String signature = repositoryInterface.getName() + '#' + method.getName() + '(' + parameters + ')';
        Class<?> declaringClass = method.getDeclaringClass();
        if (declaringClass != repositoryInterface) {
            return signature + " (declared in " + declaringClass.getName() + ')';
        }
        return signature;
    }
}
