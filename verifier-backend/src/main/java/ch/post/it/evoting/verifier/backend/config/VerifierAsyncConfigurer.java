/*
 * (c) Copyright 2026 Swiss Post Ltd.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package ch.post.it.evoting.verifier.backend.config;

import static com.google.common.base.Preconditions.checkArgument;

import java.util.concurrent.Executor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@EnableAsync
@Configuration
public class VerifierAsyncConfigurer implements AsyncConfigurer {

	private static final Logger LOGGER = LoggerFactory.getLogger(VerifierAsyncConfigurer.class);

	private final AsyncExceptionHandler asyncExceptionHandler;
	private final int maxConcurrent;

	VerifierAsyncConfigurer(@Lazy final AsyncExceptionHandler asyncExceptionHandler,
			@Value("${verifier.verification.max-concurrent}") final int maxConcurrent) {
		LOGGER.debug("Configuring the verification executor... [maxConcurrent: {}]", maxConcurrent);

		this.asyncExceptionHandler = asyncExceptionHandler;
		checkArgument(maxConcurrent >= 1, "The maximum number of concurrent verifications must be at least 1. [maxConcurrent: %s]", maxConcurrent);
		this.maxConcurrent = maxConcurrent;
	}

	@Override
	public Executor getAsyncExecutor() {
		final ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
		executor.setCorePoolSize(maxConcurrent);
		executor.setMaxPoolSize(maxConcurrent);
		executor.initialize();

		return executor;
	}

	@Override
	public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
		return asyncExceptionHandler;
	}

}
