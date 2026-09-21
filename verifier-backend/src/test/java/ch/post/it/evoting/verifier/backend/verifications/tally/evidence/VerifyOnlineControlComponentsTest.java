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
package ch.post.it.evoting.verifier.backend.verifications.tally.evidence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;

import ch.post.it.evoting.cryptoprimitives.elgamal.ElGamal;
import ch.post.it.evoting.cryptoprimitives.elgamal.ElGamalFactory;
import ch.post.it.evoting.cryptoprimitives.elgamal.ElGamalMultiRecipientPublicKey;
import ch.post.it.evoting.cryptoprimitives.hashing.Hash;
import ch.post.it.evoting.cryptoprimitives.hashing.HashFactory;
import ch.post.it.evoting.cryptoprimitives.internal.mixnet.MixnetOptimizationModeContext;
import ch.post.it.evoting.cryptoprimitives.math.Base64;
import ch.post.it.evoting.cryptoprimitives.math.BaseEncodingFactory;
import ch.post.it.evoting.cryptoprimitives.math.BigIntegersOptimizations;
import ch.post.it.evoting.cryptoprimitives.math.GqElement;
import ch.post.it.evoting.cryptoprimitives.math.GqGroup;
import ch.post.it.evoting.cryptoprimitives.mixnet.MixnetFactory;
import ch.post.it.evoting.cryptoprimitives.mixnet.MixnetOptimizationMode;
import ch.post.it.evoting.cryptoprimitives.zeroknowledgeproofs.ZeroKnowledgeProof;
import ch.post.it.evoting.cryptoprimitives.zeroknowledgeproofs.ZeroKnowledgeProofFactory;
import ch.post.it.evoting.evotinglibraries.domain.election.ElectionEventContext;
import ch.post.it.evoting.evotinglibraries.domain.election.SetupComponentPublicKeys;
import ch.post.it.evoting.evotinglibraries.protocol.algorithms.preliminaries.agreementalgorithms.GetHashContextAlgorithm;
import ch.post.it.evoting.evotinglibraries.protocol.algorithms.preliminaries.electoralmodel.PrimesMappingTableAlgorithms;
import ch.post.it.evoting.evotinglibraries.protocol.algorithms.tally.mixoffline.VerifyMixDecOfflineAlgorithm;
import ch.post.it.evoting.evotinglibraries.protocol.algorithms.tally.mixoffline.VerifyVotingClientProofsAlgorithm;
import ch.post.it.evoting.evotinglibraries.protocol.algorithms.tally.mixonline.GetMixnetInitialCiphertextsAlgorithm;
import ch.post.it.evoting.evotinglibraries.toolbox.BigIntegerExponentiationOptimizer;
import ch.post.it.evoting.verifier.backend.VerificationResult;
import ch.post.it.evoting.verifier.backend.tools.TranslationHelper;
import ch.post.it.evoting.verifier.backend.verifications.tally.TallyVerificationSuite;
import ch.post.it.evoting.verifier.backend.verifications.tally.TallyVerificationTest;

import uk.org.webcompere.systemstubs.environment.EnvironmentVariables;
import uk.org.webcompere.systemstubs.jupiter.SystemStub;
import uk.org.webcompere.systemstubs.jupiter.SystemStubsExtension;

@ExtendWith({ SystemStubsExtension.class })
@DisplayName("VerifyOnlineControlComponentsEvidence with")
class VerifyOnlineControlComponentsTest extends TallyVerificationTest {

	private static final BigIntegersOptimizations.BlockWidth BLOCK_WIDTH = BigIntegersOptimizations.BlockWidth.TINY;

	private static VerifyOnlineControlComponentsAlgorithm verifyOnlineControlComponentsAlgorithm;
	private static BigIntegerExponentiationOptimizer bigIntegerExponentiationOptimizer;

	@SystemStub
	private static EnvironmentVariables environmentVariables;

	@BeforeAll
	static void setUpAll() {
		environmentVariables.set("SECURITY_LEVEL", "STANDARD");

		final Hash hash = HashFactory.createHash();
		final Base64 base64 = BaseEncodingFactory.createBase64();
		final ElGamal elGamal = ElGamalFactory.createElGamal();
		final ZeroKnowledgeProof zeroKnowledgeProof = ZeroKnowledgeProofFactory.createZeroKnowledgeProof();
		final PrimesMappingTableAlgorithms primesMappingTableAlgorithms = new PrimesMappingTableAlgorithms();
		final GetHashContextAlgorithm getHashContextAlgorithm = new GetHashContextAlgorithm(base64, hash, primesMappingTableAlgorithms);

		final VerifyMixDecOfflineAlgorithm verifyMixDecOfflineAlgorithm = new VerifyMixDecOfflineAlgorithm(elGamal, MixnetFactory.createMixnet(),
				zeroKnowledgeProof);
		final VerifyVotingClientProofsAlgorithm verifyVotingClientProofsAlgorithm = new VerifyVotingClientProofsAlgorithm(zeroKnowledgeProof,
				getHashContextAlgorithm, primesMappingTableAlgorithms);
		final GetMixnetInitialCiphertextsAlgorithm getMixnetInitialCiphertextsAlgorithm = new GetMixnetInitialCiphertextsAlgorithm(hash, base64,
				elGamal);

		bigIntegerExponentiationOptimizer = spy(new BigIntegerExponentiationOptimizer(BLOCK_WIDTH));

		final VerifyOnlineControlComponentsBallotBoxAlgorithm verifyOnlineControlComponentsBallotBoxAlgorithm = new VerifyOnlineControlComponentsBallotBoxAlgorithm(
				verifyMixDecOfflineAlgorithm, verifyVotingClientProofsAlgorithm, getMixnetInitialCiphertextsAlgorithm, primesMappingTableAlgorithms);

		verifyOnlineControlComponentsAlgorithm = spy(
				new VerifyOnlineControlComponentsAlgorithm(verifyOnlineControlComponentsBallotBoxAlgorithm));

		verification = new VerifyOnlineControlComponents(resultPublisherServiceMock, electionDataExtractionService,
				verifyOnlineControlComponentsAlgorithm, primesMappingTableAlgorithms, bigIntegerExponentiationOptimizer, BLOCK_WIDTH);
	}

	@BeforeEach
	void setUp() {
		reset(verifyOnlineControlComponentsAlgorithm);
		reset(bigIntegerExponentiationOptimizer);
	}

	@Test
	@DisplayName("valid input files is successful")
	void validInputFiles() {
		try (final var _ = MixnetOptimizationModeContext.set(MixnetOptimizationMode.COMPUTATION_OPTIMIZED)) {
			final VerificationResult verificationResult = verification.verify(datasetPath);

			final VerificationResult expectedResult = VerificationResult.success(verification.getVerificationDefinition());
			assertEquals(expectedResult, verificationResult);
		}
	}

	@Test
	@DisplayName("algorithm returning false is failed")
	void algorithmReturningFalse() {
		doReturn(false).when(verifyOnlineControlComponentsAlgorithm).verifyOnlineControlComponents(any(), any());

		final VerificationResult result = verification.verify(datasetPath);

		final VerificationResult expectedResult = VerificationResult.failure(verification.getVerificationDefinition(),
				TranslationHelper.getFromResourceBundle(TallyVerificationSuite.RESOURCE_BUNDLE_NAME, "tally.verification1001.nok.message"));
		assertEquals(expectedResult, result);
	}

	@Test
	@DisplayName("valid input files prepares fixed-base optimizations for EL_pk,0 and pk_CCR_tilde")
	void validInputFilesPreparesFixedBaseOptimizations() {
		final SetupComponentPublicKeys setupComponentPublicKeys = electionDataExtractionService.getSetupComponentPublicKeysPayload(datasetPath)
				.getSetupComponentPublicKeys();
		final GqElement expectedElectionPublicKeyZero = setupComponentPublicKeys.electionPublicKey().get(0);
		final ElGamalMultiRecipientPublicKey choiceReturnCodesEncryptionPublicKey = setupComponentPublicKeys.choiceReturnCodesEncryptionPublicKey();
		final GqGroup encryptionGroup = choiceReturnCodesEncryptionPublicKey.getGroup();
		final PrimesMappingTableAlgorithms primesMappingTableAlgorithms = new PrimesMappingTableAlgorithms();
		final ElectionEventContext electionEventContext = electionDataExtractionService.getElectionEventContext(datasetPath);
		final Set<GqElement> expectedChoiceReturnCodesEncryptionPublicKeyTildes = electionEventContext.verificationCardSetContexts().stream()
				.map(verificationCardSetContext -> primesMappingTableAlgorithms.getPsi(verificationCardSetContext.getPrimesMappingTable()))
				.map(psi -> choiceReturnCodesEncryptionPublicKey.stream()
						.limit(psi)
						.reduce(encryptionGroup.getIdentity(), GqElement::multiply))
				.collect(Collectors.toSet());

		try (final var _ = MixnetOptimizationModeContext.set(MixnetOptimizationMode.COMPUTATION_OPTIMIZED)) {
			final VerificationResult verificationResult = verification.verify(datasetPath);

			assertEquals(VerificationResult.success(verification.getVerificationDefinition()), verificationResult);
		}

		@SuppressWarnings("unchecked")
		final ArgumentCaptor<Collection<GqElement>> basesCaptor = ArgumentCaptor.forClass(Collection.class);
		verify(bigIntegerExponentiationOptimizer, atLeastOnce())
				.addOptimization(basesCaptor.capture(), any(GqGroup.class), eq(BLOCK_WIDTH));
		verify(bigIntegerExponentiationOptimizer, atLeastOnce())
				.removeOptimization(any(Collection.class), any(GqGroup.class));
		final List<GqElement> optimizedBases = basesCaptor.getAllValues().stream()
				.flatMap(Collection::stream)
				.toList();

		assertTrue(optimizedBases.contains(expectedElectionPublicKeyZero),
				"A fixed-base optimization must be prepared for EL_pk,0.");
		assertTrue(expectedChoiceReturnCodesEncryptionPublicKeyTildes.stream().anyMatch(optimizedBases::contains),
				"A fixed-base optimization must be prepared for pk_CCR_tilde.");
	}

}
