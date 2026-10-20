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
package ch.post.it.evoting.verifier.protocol.setup.consistency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import ch.post.it.evoting.cryptoprimitives.collection.ImmutableList;
import ch.post.it.evoting.cryptoprimitives.math.Random;
import ch.post.it.evoting.cryptoprimitives.math.RandomFactory;
import ch.post.it.evoting.evotinglibraries.domain.configuration.SetupComponentTallyDataPayload;
import ch.post.it.evoting.verifier.backend.VerificationResult;
import ch.post.it.evoting.verifier.backend.tools.ElectionDataExtractionService;
import ch.post.it.evoting.verifier.backend.tools.TranslationHelper;
import ch.post.it.evoting.verifier.protocol.setup.SetupVerificationSuite;
import ch.post.it.evoting.verifier.protocol.setup.SetupVerificationTest;

@DisplayName("VerifyVerificationCardIdsConsistencyService with")
class VerifyVerificationCardIdsConsistencyServiceTest extends SetupVerificationTest {

	@BeforeAll
	static void setUpAll() {
		verification = new VerifyVerificationCardIdsConsistencyService(resultPublisherServiceMock, electionDataExtractionService);
	}

	@Test
	@DisplayName("valid input files is successful")
	void validInputFiles() {
		final VerificationResult verificationResult = verification.verify(datasetPath);

		final VerificationResult expectedResult = VerificationResult.success(verification.getVerificationDefinition());
		assertEquals(expectedResult, verificationResult);
	}

	@Test
	@DisplayName("inconsistent verification card ids is failed")
	void inconsistentVerificationCardIds() {
		final ImmutableList<SetupComponentTallyDataPayload> setupComponentTallyDataPayloads = electionDataExtractionService
				.getSetupComponentTallyDataPayloads(datasetPath).collect(ImmutableList.toImmutableList());

		final Random random = RandomFactory.createRandom();
		final int modifiedIndex = random.genRandomInteger(setupComponentTallyDataPayloads.size());

		final SetupComponentTallyDataPayload setupComponentTallyDataPayloadSpy = spy(setupComponentTallyDataPayloads.get(modifiedIndex));
		doReturn(ImmutableList.emptyList()).when(setupComponentTallyDataPayloadSpy).getVerificationCardIds();

		final ImmutableList<SetupComponentTallyDataPayload> modifiedSetupComponentTallyDataPayloads = setupComponentTallyDataPayloads.subList(0,
						modifiedIndex)
				.append(setupComponentTallyDataPayloadSpy)
				.append(setupComponentTallyDataPayloads.subList(modifiedIndex + 1, setupComponentTallyDataPayloads.size()));

		final ElectionDataExtractionService electionDataExtractionServiceSpy = spy(electionDataExtractionService);
		doAnswer(invocation -> modifiedSetupComponentTallyDataPayloads.stream()).when(electionDataExtractionServiceSpy)
				.getSetupComponentTallyDataPayloads(datasetPath);

		final VerifyVerificationCardIdsConsistencyService verifyVerificationCardIdsConsistency = new VerifyVerificationCardIdsConsistencyService(
				resultPublisherServiceMock, electionDataExtractionServiceSpy);

		final VerificationResult result = verifyVerificationCardIdsConsistency.verify(datasetPath);

		final VerificationResult expectedResult = VerificationResult.failure(verification.getVerificationDefinition(),
				TranslationHelper.getFromResourceBundle(SetupVerificationSuite.RESOURCE_BUNDLE_NAME, "setup.verification307.nok.message"));
		assertEquals(expectedResult, result);
	}

	@Test
	@DisplayName("duplicate verification card id across verification card sets is failed")
	void duplicateVerificationCardIdAcrossVerificationCardSets() {
		final ImmutableList<SetupComponentTallyDataPayload> setupComponentTallyDataPayloads = electionDataExtractionService
				.getSetupComponentTallyDataPayloads(datasetPath).collect(ImmutableList.toImmutableList());

		assumeTrue(setupComponentTallyDataPayloads.size() >= 2, "This test assumes at least two verification card sets exist.");

		final Random random = RandomFactory.createRandom();
		final int firstIndex = random.genRandomInteger(setupComponentTallyDataPayloads.size());
		final int secondIndex = (firstIndex + 1 + random.genRandomInteger(setupComponentTallyDataPayloads.size() - 1))
				% setupComponentTallyDataPayloads.size();

		final ImmutableList<String> firstVerificationCardIds = setupComponentTallyDataPayloads.get(firstIndex).getVerificationCardIds();
		final SetupComponentTallyDataPayload secondSetupComponentTallyDataPayload = setupComponentTallyDataPayloads.get(secondIndex);
		final ImmutableList<String> secondVerificationCardIds = secondSetupComponentTallyDataPayload.getVerificationCardIds();

		// Replace one verification card id of the second set by one of the first set, keeping the number of verification card ids unchanged.
		final String duplicateVerificationCardId = firstVerificationCardIds.get(random.genRandomInteger(firstVerificationCardIds.size()));
		final int replacedIndex = random.genRandomInteger(secondVerificationCardIds.size());
		final ImmutableList<String> secondVerificationCardIdsWithDuplicate = secondVerificationCardIds.subList(0, replacedIndex)
				.append(duplicateVerificationCardId)
				.append(secondVerificationCardIds.subList(replacedIndex + 1, secondVerificationCardIds.size()));

		final SetupComponentTallyDataPayload setupComponentTallyDataPayloadSpy = spy(secondSetupComponentTallyDataPayload);
		doReturn(secondVerificationCardIdsWithDuplicate).when(setupComponentTallyDataPayloadSpy).getVerificationCardIds();

		final ImmutableList<SetupComponentTallyDataPayload> modifiedSetupComponentTallyDataPayloads = setupComponentTallyDataPayloads.subList(0,
						secondIndex)
				.append(setupComponentTallyDataPayloadSpy)
				.append(setupComponentTallyDataPayloads.subList(secondIndex + 1, setupComponentTallyDataPayloads.size()));

		final ElectionDataExtractionService electionDataExtractionServiceSpy = spy(electionDataExtractionService);
		doAnswer(invocation -> modifiedSetupComponentTallyDataPayloads.stream()).when(electionDataExtractionServiceSpy)
				.getSetupComponentTallyDataPayloads(datasetPath);

		final VerifyVerificationCardIdsConsistencyService verifyVerificationCardIdsConsistency = new VerifyVerificationCardIdsConsistencyService(
				resultPublisherServiceMock, electionDataExtractionServiceSpy);

		final VerificationResult result = verifyVerificationCardIdsConsistency.verify(datasetPath);

		final VerificationResult expectedResult = VerificationResult.failure(verification.getVerificationDefinition(),
				TranslationHelper.getFromResourceBundle(SetupVerificationSuite.RESOURCE_BUNDLE_NAME, "setup.verification307.nok.message"));
		assertEquals(expectedResult, result);
	}

}
