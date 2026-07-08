package com.analytics.security.controller;

import com.analytics.constant.AppConstants;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class LoginPageController {

	@GetMapping(AppConstants.PATH_LOGIN)
	public String login() {
		return "redirect:" + AppConstants.PATH_LOGIN_HTML;
	}
}
