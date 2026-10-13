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

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.mockito.Mockito.mock;

import java.util.concurrent.Executor;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@DisplayName("VerifierAsyncConfigurer")
class VerifierAsyncConfigurerTest {

	private static AsyncExceptionHandler asyncExceptionHandler;

	@BeforeAll
	static void setUpAll() {
		asyncExceptionHandler = mock(AsyncExceptionHandler.class);
	}

	@Nested
	@DisplayName("constructed with")
	class ConstructorTest {

		@ParameterizedTest(name = "maxConcurrent {0} does not throw")
		@ValueSource(ints = { 1, 3, 10 })
		@DisplayName("a value >= 1 does not throw")
		void validMaxConcurrent(final int maxConcurrent) {
			assertDoesNotThrow(() -> new VerifierAsyncConfigurer(asyncExceptionHandler, maxConcurrent));
		}

		@ParameterizedTest(name = "maxConcurrent {0} throws IllegalArgumentException")
		@ValueSource(ints = { 0, -1, -10 })
		@DisplayName("a value < 1 throws IllegalArgumentException with the expected message")
		void invalidMaxConcurrent(final int maxConcurrent) {
			final IllegalArgumentException exception = assertThrowsExactly(IllegalArgumentException.class,
					() -> new VerifierAsyncConfigurer(asyncExceptionHandler, maxConcurrent));
			assertEquals("The maximum number of concurrent verifications must be at least 1. [maxConcurrent: %s]".formatted(maxConcurrent),
					exception.getMessage());
		}
	}

	@Nested
	@DisplayName("getAsyncExecutor")
	class GetAsyncExecutorTest {

		@ParameterizedTest(name = "creates a fixed thread pool of size {0}")
		@ValueSource(ints = { 1, 3, 10 })
		@DisplayName("creates a fixed-size thread pool with corePoolSize and maxPoolSize equal to maxConcurrent")
		void createsFixedSizePool(final int maxConcurrent) {
			final VerifierAsyncConfigurer configurer = new VerifierAsyncConfigurer(asyncExceptionHandler, maxConcurrent);

			final Executor executor = configurer.getAsyncExecutor();

			final ThreadPoolTaskExecutor threadPoolTaskExecutor = assertInstanceOf(ThreadPoolTaskExecutor.class, executor);
			assertEquals(maxConcurrent, threadPoolTaskExecutor.getCorePoolSize());
			assertEquals(maxConcurrent, threadPoolTaskExecutor.getMaxPoolSize());
		}
	}
}
