package com.analytics.http;

import org.jspecify.annotations.NonNull;
import org.springframework.beans.BeansException;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.stereotype.Component;

@Component
public class StaticContextHolder implements ApplicationContextAware {

	private static ApplicationContext applicationContext;

	@Override
	public void setApplicationContext(@NonNull ApplicationContext context) throws BeansException {
		StaticContextHolder.applicationContext = context;
	}

	public static <T> T getBean(Class<T> type) {
		if (applicationContext == null) {
			throw new IllegalStateException("ApplicationContext is not initialized yet");
		}
		return applicationContext.getBean(type);
	}
}
