package lending.security;

import bear.resource.Resource;
import java.util.Map;
import org.aopalliance.intercept.MethodInvocation;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.authorization.method.MethodAuthorizationDeniedHandler;
import org.springframework.stereotype.Component;

@Component
class StaffOnlyAnswer implements MethodAuthorizationDeniedHandler {
    @Override
    public Object handleDeniedInvocation(MethodInvocation invocation, AuthorizationResult result) {
        return Resource.refused(403, Map.of("message", "この画面は窓口の人だけが使えます"));
    }
}
