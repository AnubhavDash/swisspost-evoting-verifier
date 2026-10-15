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
package ch.post.it.evoting.verifier.backend.controller;

import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import ch.post.it.evoting.verifier.backend.processor.VerifierProcessor;

@DisplayName("VerifierController with")
class VerifierControllerTest {

	private VerifierController controller;
	private VerifierProcessor processorMock;

	@BeforeEach
	void setup() {
		processorMock = mock(VerifierProcessor.class);
		controller = new VerifierController(processorMock);
	}

	@Test
	@DisplayName("setup block querying the processor for the setup verifications gets the verification list")
	void getVerificationList() {
		controller.getVerificationList("setup");
		verify(processorMock, atLeast(1)).getVerifications("setup");
	}

}
