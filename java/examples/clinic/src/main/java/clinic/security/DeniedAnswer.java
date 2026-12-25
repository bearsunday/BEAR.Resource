package clinic.security;

import bear.resource.Resource;
import java.util.Map;
import org.aopalliance.intercept.MethodInvocation;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.authorization.method.MethodAuthorizationDeniedHandler;
import org.springframework.stereotype.Component;

@Component
class DeniedAnswer implements MethodAuthorizationDeniedHandler {
    @Override
    public Object handleDeniedInvocation(MethodInvocation invocation, AuthorizationResult result) {
        return Resource.refused(403, Map.of("message", invocation.getMethod().isAnnotationPresent(ReceptionOnly.class)
                ? "受付だけが使えます" : "患者だけが使えます"));
    }
}
