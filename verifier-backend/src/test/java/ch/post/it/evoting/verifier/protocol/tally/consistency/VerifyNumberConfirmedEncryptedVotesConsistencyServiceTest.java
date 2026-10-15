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
package ch.post.it.evoting.verifier.protocol.tally.consistency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import ch.post.it.evoting.cryptoprimitives.collection.ImmutableList;
import ch.post.it.evoting.evotinglibraries.domain.tally.ControlComponentBallotBoxPayload;
import ch.post.it.evoting.verifier.backend.VerificationResult;
import ch.post.it.evoting.verifier.backend.tools.ElectionDataExtractionService;
import ch.post.it.evoting.verifier.backend.tools.TranslationHelper;
import ch.post.it.evoting.verifier.protocol.setup.SetupVerificationSuite;
import ch.post.it.evoting.verifier.protocol.tally.TallyVerificationTest;

@DisplayName("VerifyNumberConfirmedEncryptedVotesConsistencyService with")
class VerifyNumberConfirmedEncryptedVotesConsistencyServiceTest extends TallyVerificationTest {

	@BeforeAll
	static void setUpAll() {
		verification = new VerifyNumberConfirmedEncryptedVotesConsistencyService(resultPublisherServiceMock, pathService, electionDataExtractionService);
	}

	@Test
	@DisplayName("valid input files is successful")
	void validInputFiles() {
		final VerificationResult verificationResult = verification.verify(datasetPath);

		final VerificationResult expectedResult = VerificationResult.success(verification.getVerificationDefinition());
		assertEquals(expectedResult, verificationResult);
	}

	@Test
	@DisplayName("inconsistent number of confirmed encrypted votes failed")
	void inconsistentNumberConfirmedEncryptedVotes() {
		final ControlComponentBallotBoxPayload controlComponentBallotBoxPayload = mock(ControlComponentBallotBoxPayload.class);
		when(controlComponentBallotBoxPayload.getConfirmedEncryptedVotes()).thenReturn(ImmutableList.emptyList());

		final ElectionDataExtractionService electionDataExtractionServiceSpy = spy(electionDataExtractionService);
		doAnswer(invocationOnMock -> Stream.of(controlComponentBallotBoxPayload)).when(electionDataExtractionServiceSpy)
				.getControlComponentBallotBoxPayloadsOrderedByNodeId(any());

		final VerifyNumberConfirmedEncryptedVotesConsistencyService verifyNumberConfirmedEncryptedVotesConsistency =
				new VerifyNumberConfirmedEncryptedVotesConsistencyService(resultPublisherServiceMock, pathService, electionDataExtractionServiceSpy);

		final VerificationResult result = verifyNumberConfirmedEncryptedVotesConsistency.verify(datasetPath);

		final VerificationResult expectedResult = VerificationResult.failure(verification.getVerificationDefinition(),
				TranslationHelper.getFromResourceBundle(SetupVerificationSuite.RESOURCE_BUNDLE_NAME, "tally.verification811.nok.message"));
		assertEquals(expectedResult, result);
	}

}
