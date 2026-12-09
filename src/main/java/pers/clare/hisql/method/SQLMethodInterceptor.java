package pers.clare.hisql.method;

import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.springframework.aop.ProxyMethodInvocation;
import pers.clare.hisql.annotation.SqlOptions;
import pers.clare.hisql.exception.HiSqlException;
import pers.clare.hisql.service.SQLService;
import pers.clare.hisql.support.RepositoryMethod;
import pers.clare.hisql.util.ClassUtil;
import pers.clare.hisql.util.ExceptionUtil;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

public class SQLMethodInterceptor implements MethodInterceptor {
    private final Class<?> repositoryInterface;
    private final Object target;
    private final Map<Method, Method> methodMap = new HashMap<>();
    private final Map<Method, MethodInterceptor> methodInterceptorMap;

    public SQLMethodInterceptor(
            Class<?> interfaceClass
            , SQLService service
            , Object target
    ) {
        this.repositoryInterface = interfaceClass;
        this.target = target;
        this.methodInterceptorMap = SQLMethodFactory.create(interfaceClass, service);
        Class<?> targetClass = target.getClass();
        Method targetMethod;
        for (Method method : ClassUtil.getMethods(interfaceClass)) {
            if (method.isAnnotationPresent(SqlOptions.class) && methodInterceptorMap.containsKey(method)) continue;
            try {
                targetMethod = targetClass.getMethod(method.getName(), method.getParameterTypes());
                this.methodMap.put(method, targetMethod);
            } catch (NoSuchMethodException ignored) {
            }
        }
    }

    @Override
    public Object invoke(MethodInvocation methodInvocation) throws Throwable {
        Method repositoryMethod = methodInvocation.getMethod();
        try {
            Method method = this.methodMap.get(repositoryMethod);
            if (method == null) {
                MethodInterceptor handler = methodInterceptorMap.get(repositoryMethod);
                if (handler == null)
                    throw new HiSqlException("%s not found", repositoryMethod);
                return handler.invoke(methodInvocation);
            } else {
                return method.invoke(target, methodInvocation.getArguments());
            }
        } catch (Throwable e) {
            Class<?> proxyType = methodInvocation instanceof ProxyMethodInvocation invocation
                    ? invocation.getProxy().getClass() : null;
            throw ExceptionUtil.addRepositoryMethod(new RepositoryMethod(repositoryInterface, repositoryMethod), proxyType, e);
        }
    }
}
