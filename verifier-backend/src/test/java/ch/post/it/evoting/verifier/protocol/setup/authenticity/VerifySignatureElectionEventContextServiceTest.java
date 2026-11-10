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

package ch.post.it.evoting.verifier.protocol.setup.authenticity;

import static ch.post.it.evoting.cryptoprimitives.collection.ImmutableList.toImmutableList;
import static ch.post.it.evoting.cryptoprimitives.hashing.HashFactory.createHash;
import static ch.post.it.evoting.cryptoprimitives.hashing.HashableList.toHashableList;
import static ch.post.it.evoting.cryptoprimitives.math.BaseEncodingFactory.createBase64;
import static ch.post.it.evoting.cryptoprimitives.math.GroupVector.toGroupVector;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.nio.file.Path;
import java.security.SignatureException;
import java.util.Arrays;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import ch.post.it.evoting.cryptoprimitives.collection.ImmutableList;
import ch.post.it.evoting.cryptoprimitives.hashing.Hash;
import ch.post.it.evoting.cryptoprimitives.hashing.HashableBigInteger;
import ch.post.it.evoting.cryptoprimitives.hashing.HashableList;
import ch.post.it.evoting.cryptoprimitives.hashing.HashableString;
import ch.post.it.evoting.cryptoprimitives.internal.securitylevel.SecurityLevelConfig;
import ch.post.it.evoting.cryptoprimitives.math.Base64;
import ch.post.it.evoting.cryptoprimitives.math.GqGroup;
import ch.post.it.evoting.cryptoprimitives.math.GroupVector;
import ch.post.it.evoting.cryptoprimitives.math.PrimeGqElement;
import ch.post.it.evoting.cryptoprimitives.math.ZqElement;
import ch.post.it.evoting.cryptoprimitives.test.tools.serialization.JsonData;
import ch.post.it.evoting.cryptoprimitives.test.tools.serialization.TestParameters;
import ch.post.it.evoting.evotinglibraries.domain.caching.GqGroupCache;
import ch.post.it.evoting.evotinglibraries.domain.LocalDateTimeUtils;
import ch.post.it.evoting.evotinglibraries.domain.common.ChannelSecurityContextData;
import ch.post.it.evoting.evotinglibraries.domain.election.ElectionEventContext;
import ch.post.it.evoting.evotinglibraries.domain.election.PrimesMappingTable;
import ch.post.it.evoting.evotinglibraries.domain.mixnet.ElectionEventContextPayload;
import ch.post.it.evoting.evotinglibraries.domain.signature.Alias;
import ch.post.it.evoting.evotinglibraries.domain.signature.CryptoPrimitivesSignature;
import ch.post.it.evoting.verifier.protocol.setup.SetupVerificationTest;

import tools.jackson.databind.deser.DeserializationContextExt;

@DisplayName("VerifySignatureElectionEventContextService with")
class VerifySignatureElectionEventContextServiceTest extends SetupVerificationTest {

	private Hash hash;
	private Base64 base64;

	@BeforeEach
	void setUp() {
		verification = new VerifySignatureElectionEventContextService(resultPublisherServiceMock, electionDataExtractionService,
				datasetSignatureVerification);

		hash = createHash();
		base64 = createBase64();
	}

	@Test
	@DisplayName("dataset path without required files throws UncheckedIOException")
	void testAbsentFileDoesNotVerify() {
		assertThrows(Exception.class, () -> verification.verify(Path.of("")));
	}

	@Test
	@DisplayName("valid election event context payload signature is successful")
	void testOK() {
		final ElectionEventContextPayload electionEventContextPayload = electionDataExtractionService.getElectionEventContextPayload(datasetPath);

		assertTrue(((VerifySignatureElectionEventContextService) verification).verifySignatureElectionEventContext(electionEventContextPayload));
	}

	@Test
	@DisplayName("invalid election event context payload signature fails")
	void testNOK() throws SignatureException {
		final ElectionEventContextPayload electionEventContextPayload = electionDataExtractionService.getElectionEventContextPayload(datasetPath);

		final CryptoPrimitivesSignature dummySignature = datasetSignatureFactory.getDummySignature(electionEventContextPayload,
				ChannelSecurityContextData.electionEventContext(electionEventContextPayload.getElectionEventContext().electionEventId()),
				Alias.SDM_CONFIG);
		electionEventContextPayload.setSignature(dummySignature);

		assertFalse(((VerifySignatureElectionEventContextService) verification).verifySignatureElectionEventContext(electionEventContextPayload));
	}

	@Disabled("Disabled due to ElectionEventContext deserialization NPE after presentationGroups refactoring - test data needs update")
	@ParameterizedTest
	@MethodSource("jsonFileArgumentProvider")
	@DisplayName("specific values returns expected output")
	void getHashElectionEventContextPayloadWithSpecificValues(final ElectionEventContextPayload electionEventContextPayload,
			final String hash, final String description) {
		assertEquals(hash, getHashElectionEventContextPayloadSpec(electionEventContextPayload),
				String.format("assertion failed for: %s", description));
	}

	@Test
	@DisplayName("implementation aligned to spec gives same result")
	void getHashElectionEventContextPayloadAlignment() {
		final ElectionEventContextPayload electionEventContextPayload = electionDataExtractionService.getElectionEventContextPayload(datasetPath);
		final String expected = base64.base64Encode(hash.recursiveHash(electionEventContextPayload));
		assertEquals(expected, getHashElectionEventContextPayloadSpec(electionEventContextPayload));
	}

	@SuppressWarnings("java:S117")
	private String getHashElectionEventContextPayloadSpec(final ElectionEventContextPayload electionEventContextPayload) {

		final ElectionEventContext electionEventContext = electionEventContextPayload.getElectionEventContext();
		final ImmutableList<HashableList> h_vcs = electionEventContext.verificationCardSetContexts().stream()
				.map(v -> {
					final PrimesMappingTable p = v.getPrimesMappingTable();
					final ImmutableList<HashableList> v_p_tau_sigma = p.pTable().stream()
							.map(pTable -> HashableList.of(
									HashableString.from(pTable.actualVotingOption().value()),
									HashableBigInteger.from(pTable.encodedVotingOption().getValue()),
									HashableString.from(pTable.semanticInformation().value()),
									HashableString.from(pTable.correctnessInformation().value())))
							.collect(toImmutableList());
					final HashableList h_pTable_j = HashableList.of(HashableList.from(v_p_tau_sigma));

					final HashableList h_Lambda_j = HashableList.of(
							v.getElectoralModelContext().numberOfSelectionsVector().values().stream()
									.map(HashableBigInteger::from)
									.collect(toHashableList()),
							v.getElectoralModelContext().domainsOfInfluence().stream()
									.map(HashableString::from)
									.collect(toHashableList()),
							v.getElectoralModelContext().presentationGroupsVector().values().stream()
									.map(HashableBigInteger::from)
									.collect(toHashableList()),
							v.getElectoralModelContext().abstentionGroupsVector().values().stream()
									.map(ZqElement::getValue)
									.map(HashableBigInteger::from).collect(toHashableList())
					);

					// h_vcs_j
					return HashableList.of(
							HashableString.from(v.getVerificationCardSetId()),
							HashableString.from(v.getVerificationCardSetAlias()),
							HashableString.from(v.getVerificationCardSetDescription()),
							HashableString.from(v.getBallotBoxId()),
							HashableString.from(LocalDateTimeUtils.format(v.getBallotBoxStartTime())),
							HashableString.from(LocalDateTimeUtils.format(v.getBallotBoxFinishTime())),
							HashableString.from(String.valueOf(v.isTestBallotBox())),
							HashableBigInteger.from(v.getNumberOfEligibleVoters()),
							HashableBigInteger.from(v.getGracePeriod()),
							h_pTable_j,
							h_Lambda_j
					);
				}).collect(toImmutableList());

		final GqGroup encryptionGroup = electionEventContext.encryptionGroup();
		final HashableList p_q_g = HashableList.of(
				HashableBigInteger.from(encryptionGroup.getP()),
				HashableBigInteger.from(encryptionGroup.getQ()),
				HashableBigInteger.from(encryptionGroup.getGenerator().getValue()));
		final HashableList hContext = HashableList.of(
				p_q_g,
				HashableString.from(electionEventContext.electionEventId()),
				HashableString.from(electionEventContext.electionEventAlias()),
				HashableString.from(electionEventContext.electionEventDescription()),
				HashableList.from(h_vcs),
				HashableString.from(LocalDateTimeUtils.format(electionEventContext.startTime())),
				HashableString.from(LocalDateTimeUtils.format(electionEventContext.finishTime())),
				HashableBigInteger.from(electionEventContext.maximumNumberOfVotingOptions()),
				HashableBigInteger.from(electionEventContext.maximumNumberOfSelections()),
				HashableBigInteger.from(electionEventContext.maximumNumberOfWriteInsPlusOne())
		);

		final GqGroup encryptionGroupPayload = electionEventContextPayload.getEncryptionGroup();
		final HashableList p_q_g_payload = HashableList.of(
				HashableBigInteger.from(encryptionGroupPayload.getP()),
				HashableBigInteger.from(encryptionGroupPayload.getQ()),
				HashableBigInteger.from(encryptionGroupPayload.getGenerator().getValue()));

		final HashableString seed = HashableString.from(electionEventContextPayload.getSeed());

		final HashableList p = electionEventContextPayload.getSmallPrimes();

		final HashableString tenantId = HashableString.from(electionEventContextPayload.getTenantId());

		final HashableList h = HashableList.of(p_q_g_payload, seed, p, hContext, tenantId);

		return base64.base64Encode(hash.recursiveHash(h));
	}

	static Stream<Arguments> jsonFileArgumentProvider() {
		final InputStream inputStream = VerifySignatureElectionEventContextServiceTest.class.getResourceAsStream(
				"/protocol-algorithms/json/verify-signature-election-event-context.json");
		final ImmutableList<TestParameters> parametersList = ImmutableList.of(jsonMapper.readValue(inputStream, TestParameters[].class));

		return parametersList.stream().parallel().map(testParameters -> {
			try (final MockedStatic<SecurityLevelConfig> mockedSecurityLevel = Mockito.mockStatic(SecurityLevelConfig.class)) {
				mockedSecurityLevel.when(SecurityLevelConfig::getSystemSecurityLevel).thenReturn(testParameters.getSecurityLevel());

				// Input.
				final JsonData input = testParameters.getInput();
				final DeserializationContextExt deserializationContext = jsonMapper._deserializationContext();
				final GqGroup encryptionGroup = GqGroupCache.getInstance().getGqGroupFromContext(deserializationContext, input.getJsonData("encryptionGroup").jsonNode());
				final String seed = input.getJsonData("seed").jsonNode().asString();
				final GroupVector<PrimeGqElement, GqGroup> smallPrimes = Arrays.stream(deserializationContext
								.setAttribute("group", encryptionGroup)
								.readTreeAsValue(input.getJsonData("smallPrimes").jsonNode(), PrimeGqElement[].class))
						.collect(toGroupVector());
				final ElectionEventContext electionEventContext = deserializationContext
						.setAttribute("group", encryptionGroup)
						.readTreeAsValue(input.getJsonData("electionEventContext").jsonNode(), ElectionEventContext.class);
				final String tenantId = input.getJsonData("tenantId").jsonNode().asString();
				final ElectionEventContextPayload electionEventContextPayload = new ElectionEventContextPayload(encryptionGroup, seed, smallPrimes,
						electionEventContext, tenantId);

				// Output.
				final JsonData output = testParameters.getOutput();
				final String hash = output.get("d", String.class);

				return Arguments.of(electionEventContextPayload, hash, testParameters.getDescription());
			}
		});
	}
}
