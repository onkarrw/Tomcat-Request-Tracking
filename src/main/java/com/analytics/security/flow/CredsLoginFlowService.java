package com.analytics.security.flow;

import com.analytics.constant.AppConstants;
import com.analytics.exception.BusinessException;
import com.analytics.http.SystemErrorCode;
import com.analytics.security.AbstractAuthFlowService;
import com.analytics.security.AuthSessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.HashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Username/password login flow. Shares session establishment with OAuth via {@link AbstractAuthFlowService}.
 */
@Slf4j
@Service
public class CredsLoginFlowService extends AbstractAuthFlowService {

	public CredsLoginFlowService(AuthSessionService authSessionService) {
		super(authSessionService);
	}

	public void login(
			String username, String password, HttpServletRequest request, HttpServletResponse response) {
		if (username == null
				|| password == null
				|| !AppConstants.DEMO_USERNAME.equals(username)
				|| !AppConstants.DEMO_PASSWORD.equals(password)) {
			log.warn("Credentials login failed for username={}", username);
			throw new BusinessException(
					"Username or Password is wrong",
					SystemErrorCode.INVALID_CREDENTIALS,
					HttpStatus.UNAUTHORIZED.value());
		}

		Map<String, Object> extra = new HashMap<>();
		establishSession(username, extra, request, response);
	}
}
