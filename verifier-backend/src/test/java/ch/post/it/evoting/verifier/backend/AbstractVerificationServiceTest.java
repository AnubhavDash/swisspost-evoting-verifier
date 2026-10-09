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
package ch.post.it.evoting.verifier.backend;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.nio.file.Path;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;

import ch.post.it.evoting.verifier.backend.event.SetupEvent;
import ch.post.it.evoting.verifier.backend.event.TallyEvent;
import ch.post.it.evoting.verifier.backend.processor.ResultPublisherService;

@DisplayName("AbstractVerificationService")
class AbstractVerificationServiceTest {

	private static final Path INPUT_DIRECTORY = Path.of("input");

	private static ResultPublisherService resultPublisherService;
	private static TestVerification verification;

	@BeforeAll
	static void setUpAll() {
		resultPublisherService = mock(ResultPublisherService.class);
		verification = new TestVerification(resultPublisherService);
	}

	@Nested
	@DisplayName("executeVerify")
	class ExecuteVerifyTest {

		private SetupEvent listenedEvent;

		@BeforeEach
		void setUp() {
			reset(resultPublisherService);
			listenedEvent = new SetupEvent(this, INPUT_DIRECTORY.toString());
		}

		@Test
		@DisplayName("on a non-listened event does not run the verification nor publish")
		void nonListenedEventDoesNothing() {
			final TallyEvent nonListenedEvent = new TallyEvent(this, INPUT_DIRECTORY.toString());
			verification.setBehaviour(() -> VerificationResult.success(verification.getVerificationDefinition()));

			verification.executeVerify(nonListenedEvent);

			verifyNoInteractions(resultPublisherService);
		}

		@Test
		@DisplayName("publishes the verification result when verify succeeds")
		void successPublishesResult() {
			final VerificationResult expected = VerificationResult.success(verification.getVerificationDefinition());
			verification.setBehaviour(() -> expected);

			verification.executeVerify(listenedEvent);

			verify(resultPublisherService).publish(eq(expected), anyDouble());
		}

		@ParameterizedTest(name = "publishes an error result and does not throw when verify throws {0}")
		@MethodSource("throwingBehaviours")
		void throwablePublishesErrorResult(final String throwableDescription, final Supplier<VerificationResult> throwingBehaviour) {
			verification.setBehaviour(throwingBehaviour);

			assertDoesNotThrow(() -> verification.executeVerify(listenedEvent));

			final ArgumentCaptor<VerificationResult> captor = ArgumentCaptor.forClass(VerificationResult.class);
			verify(resultPublisherService).publish(captor.capture(), anyDouble());
			assertEquals(Status.UNEXPECTED_ERROR, captor.getValue().getStatus());
		}

		private static Stream<Arguments> throwingBehaviours() {
			return Stream.of(
					arguments("an Exception", (Supplier<VerificationResult>) () -> {
						throw new IllegalStateException("verification failed");
					}),
					arguments("an Error", (Supplier<VerificationResult>) () -> {
						throw new OutOfMemoryError("out of memory");
					})
			);
		}
	}

	private static final class TestVerification extends AbstractVerificationService {

		private final VerificationDefinition definition;
		private Supplier<VerificationResult> behaviour;

		private TestVerification(final ResultPublisherService resultPublisherService) {
			super(resultPublisherService);
			this.definition = new VerificationDefinition();
			this.definition.setBlock(SetupEvent.TYPE);
			this.definition.setId("0.00");
			this.definition.setName("TestVerification");
			this.definition.setCategory(Category.EVIDENCE);
			this.definition.addVerifierEvent(SetupEvent.TYPE);
		}

		private void setBehaviour(final Supplier<VerificationResult> behaviour) {
			this.behaviour = behaviour;
		}

		@Override
		public VerificationDefinition getVerificationDefinition() {
			return definition;
		}

		@Override
		public VerificationResult verify(final Path inputDirectoryPath) {
			return behaviour.get();
		}
	}
}
