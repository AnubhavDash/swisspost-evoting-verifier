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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import ch.post.it.evoting.cryptoprimitives.collection.ImmutableList;
import ch.post.it.evoting.cryptoprimitives.elgamal.ElGamalMultiRecipientPublicKey;
import ch.post.it.evoting.cryptoprimitives.hashing.Hash;
import ch.post.it.evoting.cryptoprimitives.hashing.HashableBigInteger;
import ch.post.it.evoting.cryptoprimitives.hashing.HashableList;
import ch.post.it.evoting.cryptoprimitives.hashing.HashableString;
import ch.post.it.evoting.cryptoprimitives.internal.securitylevel.SecurityLevelConfig;
import ch.post.it.evoting.cryptoprimitives.math.Base64;
import ch.post.it.evoting.cryptoprimitives.math.GqElement;
import ch.post.it.evoting.cryptoprimitives.math.GqGroup;
import ch.post.it.evoting.cryptoprimitives.math.GroupVector;
import ch.post.it.evoting.cryptoprimitives.test.tools.serialization.JsonData;
import ch.post.it.evoting.cryptoprimitives.test.tools.serialization.TestParameters;
import ch.post.it.evoting.evotinglibraries.domain.caching.GqGroupCache;
import ch.post.it.evoting.evotinglibraries.domain.common.ChannelSecurityContextData;
import ch.post.it.evoting.evotinglibraries.domain.configuration.SetupComponentTallyDataPayload;
import ch.post.it.evoting.evotinglibraries.domain.signature.Alias;
import ch.post.it.evoting.evotinglibraries.domain.signature.CryptoPrimitivesSignature;
import ch.post.it.evoting.verifier.protocol.setup.SetupVerificationTest;

import tools.jackson.core.JsonParser;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.deser.DeserializationContextExt;

@DisplayName("VerifySignatureSetupComponentTallyDataService with")
class VerifySignatureSetupComponentTallyDataServiceTest extends SetupVerificationTest {

	private Hash hash;
	private Base64 base64;

	@BeforeEach
	void setUp() {
		verification = new VerifySignatureSetupComponentTallyDataService(resultPublisherServiceMock, electionDataExtractionService,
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
	@DisplayName("valid setup component tally data payload signature is successful")
	void testOK() {
		final SetupComponentTallyDataPayload setupComponentTallyDataPayload = electionDataExtractionService.getSetupComponentTallyDataPayloads(
						datasetPath)
				.collect(toImmutableList())
				.get(0);

		assertTrue(((VerifySignatureSetupComponentTallyDataService) verification).verifySignature(setupComponentTallyDataPayload));
	}

	@Test
	@DisplayName("invalid setup component tally data payload signature fails")
	void testNOK() throws SignatureException {
		final SetupComponentTallyDataPayload setupComponentTallyDataPayload = electionDataExtractionService.getSetupComponentTallyDataPayloads(
						datasetPath)
				.collect(toImmutableList())
				.get(0);

		final CryptoPrimitivesSignature dummySignature = datasetSignatureFactory.getDummySignature(setupComponentTallyDataPayload,
				ChannelSecurityContextData.setupComponentTallyData(setupComponentTallyDataPayload.getElectionEventId(),
						setupComponentTallyDataPayload.getVerificationCardSetId()),
				Alias.SDM_CONFIG);
		setupComponentTallyDataPayload.setSignature(dummySignature);

		assertFalse(((VerifySignatureSetupComponentTallyDataService) verification).verifySignature(setupComponentTallyDataPayload));
	}

	@ParameterizedTest
	@MethodSource("jsonFileArgumentProvider")
	@DisplayName("specific values returns expected output")
	void getHashSetupComponentTallyDataWithSpecificValues(final SetupComponentTallyDataPayload setupComponentTallyDataPayload,
			final String hash, final String description) {
		assertEquals(hash, getHashSetupComponentTallyDataSpec(setupComponentTallyDataPayload),
				String.format("assertion failed for: %s", description));
	}

	@Test
	@DisplayName("implementation aligned to spec gives same result")
	void getHashSetupComponentTallyDataAlignment() {
		final SetupComponentTallyDataPayload setupComponentTallyDataPayload = electionDataExtractionService.getSetupComponentTallyDataPayloads(
						datasetPath)
				.findFirst()
				.orElseThrow();
		final String expected = base64.base64Encode(hash.recursiveHash(setupComponentTallyDataPayload));
		assertEquals(expected, getHashSetupComponentTallyDataSpec(setupComponentTallyDataPayload));
	}

	@SuppressWarnings("java:S117")
	private String getHashSetupComponentTallyDataSpec(final SetupComponentTallyDataPayload setupComponentTallyDataPayload) {
		final GqGroup encryptionGroup = setupComponentTallyDataPayload.getEncryptionGroup();
		final HashableList p_q_g = HashableList.of(
				HashableBigInteger.from(encryptionGroup.getP()),
				HashableBigInteger.from(encryptionGroup.getQ()),
				HashableBigInteger.from(encryptionGroup.getGenerator().getValue()));

		final HashableString ee = HashableString.from(setupComponentTallyDataPayload.getElectionEventId());

		final HashableString vcs = HashableString.from(setupComponentTallyDataPayload.getVerificationCardSetId());

		final HashableList vc = setupComponentTallyDataPayload.getVerificationCardIds().stream()
				.map(HashableString::from)
				.collect(toHashableList());

		final HashableString ballotBoxDefaultTitle = HashableString.from(setupComponentTallyDataPayload.getBallotBoxDefaultTitle());

		final HashableList K = setupComponentTallyDataPayload.getVerificationCardPublicKeys().stream()
				.map(votes -> votes.stream()
						.map(GqElement::getValue)
						.map(HashableBigInteger::from)
						.collect(toHashableList()))
				.collect(toHashableList());

		final HashableList h = HashableList.of(p_q_g, ee, vcs, vc, ballotBoxDefaultTitle, K);

		return base64.base64Encode(hash.recursiveHash(h));
	}

	static Stream<Arguments> jsonFileArgumentProvider() {
		final InputStream inputStream = VerifySignatureSetupComponentTallyDataServiceTest.class.getResourceAsStream(
				"/protocol-algorithms/json/verify-signature-setup-component-tally-data.json");
		final DeserializationContextExt deserializationContext = jsonMapper._deserializationContext();
		final JsonParser parser = jsonMapper.createParser(inputStream);
		final ImmutableList<TestParameters> parametersList = deserializationContext.readValue(
				parser.readValueAsTree().traverse(parser.objectReadContext()), new TypeReference<>() {});

		return parametersList.stream().parallel().map(testParameters -> {
			try (final MockedStatic<SecurityLevelConfig> mockedSecurityLevel = Mockito.mockStatic(SecurityLevelConfig.class)) {
				mockedSecurityLevel.when(SecurityLevelConfig::getSystemSecurityLevel).thenReturn(testParameters.getSecurityLevel());

				// Input.
				final JsonData input = testParameters.getInput();
				final GqGroup encryptionGroup = GqGroupCache.getInstance().getGqGroupFromContext(deserializationContext, input.getJsonData("encryptionGroup").jsonNode());
				final String electionEventId = input.getJsonData("electionEventId").jsonNode().asString();
				final String verificationCardSetId = input.getJsonData("verificationCardSetId").jsonNode().asString();
				final ImmutableList<String> verificationCardIds = ImmutableList.from(deserializationContext
						.readValue(input.getJsonData("verificationCardIds").jsonNode().traverse(parser.objectReadContext()), new TypeReference<>() {
						}));
				final String ballotBoxDefaultTitle = input.getJsonData("ballotBoxDefaultTitle").jsonNode().asString();
				final GroupVector<ElGamalMultiRecipientPublicKey, GqGroup> verificationCardPublicKeys = Arrays.stream(deserializationContext
								.setAttribute("group", encryptionGroup)
								.readTreeAsValue(input.getJsonData("verificationCardPublicKeys").jsonNode(), GqElement[][].class))
						.map(GroupVector::of)
						.map(ElGamalMultiRecipientPublicKey::new)
						.collect(toGroupVector());
				final SetupComponentTallyDataPayload electionEventContextPayload = new SetupComponentTallyDataPayload(encryptionGroup,
						electionEventId, verificationCardSetId, verificationCardIds, ballotBoxDefaultTitle, verificationCardPublicKeys);

				// Output.
				final JsonData output = testParameters.getOutput();
				final String hash = output.get("d", String.class);

				return Arguments.of(electionEventContextPayload, hash, testParameters.getDescription());
			}
		});
	}
}
