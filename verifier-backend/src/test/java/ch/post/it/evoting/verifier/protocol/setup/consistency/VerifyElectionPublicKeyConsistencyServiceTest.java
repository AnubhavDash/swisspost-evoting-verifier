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
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import ch.post.it.evoting.cryptoprimitives.elgamal.ElGamal;
import ch.post.it.evoting.cryptoprimitives.elgamal.ElGamalFactory;
import ch.post.it.evoting.cryptoprimitives.elgamal.ElGamalMultiRecipientPublicKey;
import ch.post.it.evoting.cryptoprimitives.math.GqElement;
import ch.post.it.evoting.cryptoprimitives.math.GqGroup;
import ch.post.it.evoting.cryptoprimitives.math.GroupVector;
import ch.post.it.evoting.evotinglibraries.domain.election.SetupComponentPublicKeys;
import ch.post.it.evoting.evotinglibraries.domain.mixnet.SetupComponentPublicKeysPayload;
import ch.post.it.evoting.verifier.backend.VerificationResult;
import ch.post.it.evoting.verifier.backend.tools.ElectionDataExtractionService;
import ch.post.it.evoting.verifier.backend.tools.TranslationHelper;
import ch.post.it.evoting.verifier.protocol.setup.SetupVerificationSuite;
import ch.post.it.evoting.verifier.protocol.setup.SetupVerificationTest;

@DisplayName("VerifyElectionPublicKeyConsistencyService with")
class VerifyElectionPublicKeyConsistencyServiceTest extends SetupVerificationTest {

	private static final ElGamal EL_GAMAL = ElGamalFactory.createElGamal();

	@BeforeAll
	static void setupAll() {
		verification = new VerifyElectionPublicKeyConsistencyService(EL_GAMAL, electionDataExtractionService, resultPublisherServiceMock);
	}

	@Test
	@DisplayName("valid input files is successful")
	void validInputFiles() {
		final VerificationResult verificationResult = verification.verify(datasetPath);

		final VerificationResult expectedResult = VerificationResult.success(verification.getVerificationDefinition());
		assertEquals(expectedResult, verificationResult);
	}

	@Test
	@DisplayName("inconsistent EL_pk fails.")
	void inconsistentElectionEventPublicKey() {
		final SetupComponentPublicKeysPayload setupComponentPublicKeysPayload = electionDataExtractionService.getSetupComponentPublicKeysPayload(datasetPath);
		final SetupComponentPublicKeys setupComponentPublicKeys = setupComponentPublicKeysPayload.getSetupComponentPublicKeys();

		final GroupVector<GqElement, GqGroup> modifiedKeyElements = GroupVector.from(setupComponentPublicKeys.choiceReturnCodesEncryptionPublicKey()
				.getKeyElements()
				.subList(0, setupComponentPublicKeys.electoralBoardPublicKey().size()));
		final SetupComponentPublicKeys modifiedSetupComponentPublicKeys = spy(setupComponentPublicKeys);
		doReturn(new ElGamalMultiRecipientPublicKey(modifiedKeyElements)).when(modifiedSetupComponentPublicKeys).electoralBoardPublicKey();
		final SetupComponentPublicKeysPayload modifiedSetupComponentPublicKeysPayload = new SetupComponentPublicKeysPayload(
				setupComponentPublicKeysPayload.getEncryptionGroup(), setupComponentPublicKeysPayload.getElectionEventId(), modifiedSetupComponentPublicKeys);

		final ElectionDataExtractionService extractionServiceSpy = spy(electionDataExtractionService);
		doReturn(modifiedSetupComponentPublicKeysPayload).when(extractionServiceSpy).getSetupComponentPublicKeysPayload(datasetPath);

		final VerifyElectionPublicKeyConsistencyService verificationWithMock = new VerifyElectionPublicKeyConsistencyService(EL_GAMAL, extractionServiceSpy,
				resultPublisherServiceMock);

		final VerificationResult result = verificationWithMock.verify(datasetPath);
		final VerificationResult expectedResult = VerificationResult.failure(verificationWithMock.getVerificationDefinition(),
				TranslationHelper.getFromResourceBundle(SetupVerificationSuite.RESOURCE_BUNDLE_NAME, "setup.verification312.nok.message"));
		assertEquals(expectedResult, result);
	}
}
