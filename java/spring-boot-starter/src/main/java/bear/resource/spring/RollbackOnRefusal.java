package bear.resource.spring;

import bear.resource.Method;
import bear.resource.Resource;
import bear.resource.ResourceUri;
import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.jspecify.annotations.Nullable;
import org.springframework.aop.framework.Advised;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.SmartInstantiationAwareBeanPostProcessor;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import org.springframework.transaction.interceptor.TransactionAttributeSource;

/**
 * Rolls back the transaction of a resource method that answers with a refusal, as Spring does when one is thrown.
 *
 * <p>It has to run inside the transaction, and so has the check of the body. The order of an advisor cannot say that, as
 * that of the transaction is the last by default, so they are added to the end of the proxy that is already made.
 */
final class RollbackOnRefusal implements SmartInstantiationAwareBeanPostProcessor, MethodInterceptor {
    private final ObjectProvider<TransactionAttributeSource> transactions;

    RollbackOnRefusal(ObjectProvider<TransactionAttributeSource> transactions) {
        this.transactions = transactions;
    }

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) {
        if (bean instanceof Advised proxy && proxy.getTargetClass() != null && proxy.getTargetClass().isAnnotationPresent(ResourceUri.class)) {
            for (var advisor : proxy.getAdvisors()) {
                // A body that breaks its schema is a failure of the method, which nothing may have been committed of
                if (advisor instanceof JsonSchemaAdvisor) {
                    proxy.removeAdvisor(advisor);
                    proxy.addAdvisor(advisor);
                }
            }

            proxy.addAdvice(this);
        }

        return bean;
    }

    /** The proxy of a resource that is in a circle of beans is only seen here. */
    @Override
    public Object getEarlyBeanReference(Object bean, String beanName) {
        return postProcessAfterInitialization(bean, beanName);
    }

    @Override
    public @Nullable Object invoke(MethodInvocation invocation) throws Throwable {
        var answer = invocation.proceed();
        if (answer instanceof Resource<?> resource && resource.isError() && isTransactional(invocation)) {
            var status = TransactionAspectSupport.currentTransactionStatus();
            // A GET changes nothing: what it does not find must not end the transaction of its caller
            if (status.isNewTransaction() || !invocation.getMethod().getName().equals(Method.GET.handlerName())) {
                status.setRollbackOnly();
            }
        }

        return answer;
    }

    /** Whether the method has a transaction itself: that of a caller alone is for the caller. */
    private boolean isTransactional(MethodInvocation invocation) {
        var source = transactions.getIfAvailable();
        var target = invocation.getThis();

        return source != null && source.getTransactionAttribute(invocation.getMethod(), target == null ? null : target.getClass()) != null;
    }
}
