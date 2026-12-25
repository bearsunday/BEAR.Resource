package approval.security;

import bear.resource.Resource;
import java.util.Map;
import org.aopalliance.intercept.MethodInvocation;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.authorization.method.MethodAuthorizationDeniedHandler;
import org.springframework.stereotype.Component;

@Component
class ApproverOnlyAnswer implements MethodAuthorizationDeniedHandler {
    @Override
    public Object handleDeniedInvocation(MethodInvocation invocation, AuthorizationResult result) {
        return Resource.refused(403, Map.of("message", "この画面は承認者だけが使えます"));
    }
}
