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
package ch.post.it.evoting.verifier.protocol.tally.evidence;

import static ch.post.it.evoting.verifier.backend.tools.TranslationHelper.getFromResourceBundle;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import ch.post.it.evoting.cryptoprimitives.elgamal.ElGamalFactory;
import ch.post.it.evoting.cryptoprimitives.mixnet.Mixnet;
import ch.post.it.evoting.cryptoprimitives.mixnet.MixnetFactory;
import ch.post.it.evoting.cryptoprimitives.zeroknowledgeproofs.ZeroKnowledgeProof;
import ch.post.it.evoting.cryptoprimitives.zeroknowledgeproofs.ZeroKnowledgeProofFactory;
import ch.post.it.evoting.evotinglibraries.protocol.algorithms.channelsecurity.XMLSignatureService;
import ch.post.it.evoting.evotinglibraries.protocol.algorithms.preliminaries.electoralmodel.FactorizeAlgorithm;
import ch.post.it.evoting.evotinglibraries.protocol.algorithms.preliminaries.electoralmodel.PrimesMappingTableAlgorithms;
import ch.post.it.evoting.evotinglibraries.protocol.algorithms.preliminaries.writeins.DecodeWriteInsAlgorithm;
import ch.post.it.evoting.evotinglibraries.protocol.algorithms.preliminaries.writeins.IntegerToWriteInAlgorithm;
import ch.post.it.evoting.evotinglibraries.protocol.algorithms.preliminaries.writeins.IsWriteInOptionAlgorithm;
import ch.post.it.evoting.evotinglibraries.protocol.algorithms.preliminaries.writeins.QuadraticResidueToWriteInAlgorithm;
import ch.post.it.evoting.evotinglibraries.protocol.algorithms.tally.mixoffline.ProcessInvalidEncodingAlgorithm;
import ch.post.it.evoting.evotinglibraries.protocol.algorithms.tally.mixoffline.ProcessPlaintextsAlgorithm;
import ch.post.it.evoting.evotinglibraries.xml.XmlFileRepository;
import ch.post.it.evoting.verifier.backend.VerificationResult;
import ch.post.it.evoting.verifier.protocol.tally.TallyVerificationSuite;
import ch.post.it.evoting.verifier.protocol.tally.TallyVerificationTest;

import uk.org.webcompere.systemstubs.environment.EnvironmentVariables;
import uk.org.webcompere.systemstubs.jupiter.SystemStub;
import uk.org.webcompere.systemstubs.jupiter.SystemStubsExtension;
import uk.org.webcompere.systemstubs.properties.SystemProperties;

@ExtendWith({ SystemStubsExtension.class })
@DisplayName("VerifyTallyControlComponentService with")
class VerifyTallyControlComponentServiceTest extends TallyVerificationTest {

	private static final PrimesMappingTableAlgorithms PRIMES_MAPPING_TABLE_ALGORITHMS = new PrimesMappingTableAlgorithms();
	private static final IsWriteInOptionAlgorithm IS_WRITE_IN_OPTION_ALGORITHM = new IsWriteInOptionAlgorithm();
	private static final IntegerToWriteInAlgorithm INTEGER_TO_WRITE_IN_ALGORITHM = new IntegerToWriteInAlgorithm();
	private static final QuadraticResidueToWriteInAlgorithm QUADRATIC_RESIDUE_TO_WRITE_IN_ALGORITHM = new QuadraticResidueToWriteInAlgorithm(
			INTEGER_TO_WRITE_IN_ALGORITHM);
	private static final DecodeWriteInsAlgorithm DECODE_WRITE_INS_ALGORITHM = new DecodeWriteInsAlgorithm(IS_WRITE_IN_OPTION_ALGORITHM,
			QUADRATIC_RESIDUE_TO_WRITE_IN_ALGORITHM);
	private static final ProcessInvalidEncodingAlgorithm PROCESS_INVALID_ENCODING_ALGORITHM = new ProcessInvalidEncodingAlgorithm(PRIMES_MAPPING_TABLE_ALGORITHMS);
	private static final ProcessPlaintextsAlgorithm PROCESS_PLAINTEXTS_ALGORITHM = new ProcessPlaintextsAlgorithm(ElGamalFactory.createElGamal(),
			new FactorizeAlgorithm(), DECODE_WRITE_INS_ALGORITHM, PRIMES_MAPPING_TABLE_ALGORITHMS, PROCESS_INVALID_ENCODING_ALGORITHM);
	private static final VerifyProcessPlaintexts VERIFY_PROCESS_PLAINTEXTS_ALGORITHM = new VerifyProcessPlaintexts(
			PROCESS_PLAINTEXTS_ALGORITHM);
	private static final VerifyTallyControlComponentBallotBox VERIFY_TALLY_CONTROL_COMPONENT_BALLOT_BOX_ALGORITHM = new VerifyTallyControlComponentBallotBox(
			MixnetFactory.createMixnet(), ZeroKnowledgeProofFactory.createZeroKnowledgeProof(), PRIMES_MAPPING_TABLE_ALGORITHMS,
			VERIFY_PROCESS_PLAINTEXTS_ALGORITHM);
	private static final VerifyECH0222 VERIFY_TALLY_FILES_ALGORITHM = new VerifyECH0222(new XMLSignatureService(), new XmlFileRepository<>());

	@SystemStub
	private static EnvironmentVariables environmentVariables;
	@SystemStub
	private static SystemProperties systemProperties;

	@BeforeAll
	static void setUpAll() {
		environmentVariables.set("SECURITY_LEVEL", "STANDARD");
		systemProperties.set("MIXNET_OPTIMIZATION_MODE", "COMPUTATION_OPTIMIZED");
		final VerifyTallyControlComponent verifyTallyControlComponent = new VerifyTallyControlComponent(
				VERIFY_TALLY_CONTROL_COMPONENT_BALLOT_BOX_ALGORITHM, VERIFY_TALLY_FILES_ALGORITHM);

		verification = new VerifyTallyControlComponentService(electionDataExtractionService, verifyTallyControlComponent,
				resultPublisherServiceMock);
	}

	@Test
	@DisplayName("valid input files is successful")
	void verifyOk() {
		final VerificationResult result = verification.verify(datasetPath);

		final VerificationResult expectedResult = VerificationResult.success(verification.getVerificationDefinition());
		assertEquals(expectedResult, result);
	}

	@Test
	@DisplayName("decryption proof verification returning false fails")
	void verifyTallyControlComponentBallotBoxVerifyDecryptionNok() {
		final Mixnet mixnet = MixnetFactory.createMixnet();
		final ZeroKnowledgeProof zeroKnowledgeProofMock = mock(ZeroKnowledgeProof.class);
		when(zeroKnowledgeProofMock.verifyDecryption(any(), any(), any(), any(), any())).thenReturn(false);
		final PrimesMappingTableAlgorithms primesMappingTableAlgorithms = new PrimesMappingTableAlgorithms();
		final VerifyProcessPlaintexts verifyProcessPlaintextsAlgorithmMock = mock(VerifyProcessPlaintexts.class);
		when(verifyProcessPlaintextsAlgorithmMock.verifyProcessPlaintexts(any(), any())).thenReturn(true);
		final VerifyTallyControlComponentBallotBox algorithmMock = new VerifyTallyControlComponentBallotBox(mixnet, zeroKnowledgeProofMock, primesMappingTableAlgorithms, verifyProcessPlaintextsAlgorithmMock);
		final VerifyTallyControlComponent verifyTallyControlComponent = new VerifyTallyControlComponent(algorithmMock,
				VERIFY_TALLY_FILES_ALGORITHM);
		final VerifyTallyControlComponentService verificationWithMock = new VerifyTallyControlComponentService(electionDataExtractionService,
				verifyTallyControlComponent, resultPublisherServiceMock);
		final VerificationResult result = verificationWithMock.verify(datasetPath);

		final VerificationResult expectedResult = VerificationResult.failure(verificationWithMock.getVerificationDefinition(),
				getFromResourceBundle(TallyVerificationSuite.RESOURCE_BUNDLE_NAME, "tally.verification1002.nok.message"));
		assertEquals(expectedResult, result);
	}

	@Test
	@DisplayName("process plaintexts verification returning false fails")
	void verifyTallyControlComponentBallotBoxVerifyProcessPlaintextsNok() {
		final Mixnet mixnet = MixnetFactory.createMixnet();
		final ZeroKnowledgeProof zeroKnowledgeProof = ZeroKnowledgeProofFactory.createZeroKnowledgeProof();
		final PrimesMappingTableAlgorithms primesMappingTableAlgorithms = new PrimesMappingTableAlgorithms();
		final VerifyProcessPlaintexts verifyProcessPlaintextsAlgorithmMock = mock(VerifyProcessPlaintexts.class);
		when(verifyProcessPlaintextsAlgorithmMock.verifyProcessPlaintexts(any(), any())).thenReturn(false);
		final VerifyTallyControlComponentBallotBox algorithmMock = new VerifyTallyControlComponentBallotBox(mixnet, zeroKnowledgeProof, primesMappingTableAlgorithms, verifyProcessPlaintextsAlgorithmMock);
		final VerifyTallyControlComponent verifyTallyControlComponent = new VerifyTallyControlComponent(algorithmMock,
				VERIFY_TALLY_FILES_ALGORITHM);
		final VerifyTallyControlComponentService verificationWithMock = new VerifyTallyControlComponentService(electionDataExtractionService,
				verifyTallyControlComponent, resultPublisherServiceMock);
		final VerificationResult result = verificationWithMock.verify(datasetPath);

		final VerificationResult expectedResult = VerificationResult.failure(verificationWithMock.getVerificationDefinition(),
				getFromResourceBundle(TallyVerificationSuite.RESOURCE_BUNDLE_NAME, "tally.verification1002.nok.message"));
		assertEquals(expectedResult, result);
	}

	@Test
	@DisplayName("eCH-0222 verification returning false fails")
	void verifyECH0222Nok() {
		final VerifyECH0222 algorithmMock = mock(VerifyECH0222.class);
		when(algorithmMock.verifyECH0222(any())).thenReturn(false);
		final VerifyTallyControlComponent verifyTallyControlComponent = new VerifyTallyControlComponent(
				VERIFY_TALLY_CONTROL_COMPONENT_BALLOT_BOX_ALGORITHM, algorithmMock);
		final VerifyTallyControlComponentService verificationWithMock = new VerifyTallyControlComponentService(electionDataExtractionService,
				verifyTallyControlComponent, resultPublisherServiceMock);
		final VerificationResult result = verificationWithMock.verify(datasetPath);

		final VerificationResult expectedResult = VerificationResult.failure(verificationWithMock.getVerificationDefinition(),
				getFromResourceBundle(TallyVerificationSuite.RESOURCE_BUNDLE_NAME, "tally.verification1002.nok.message"));
		assertEquals(expectedResult, result);
	}
}
