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
package ch.post.it.evoting.verifier.protocol.tally.authenticity;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.KeyStoreException;
import java.security.NoSuchAlgorithmException;
import java.security.SignatureException;
import java.security.cert.Certificate;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import ch.post.it.evoting.evotinglibraries.domain.common.ChannelSecurityContextData;
import ch.post.it.evoting.evotinglibraries.domain.configuration.ControlComponentPublicKeysPayload;
import ch.post.it.evoting.evotinglibraries.domain.configuration.SetupComponentTallyDataPayload;
import ch.post.it.evoting.evotinglibraries.domain.mixnet.ElectionEventContextPayload;
import ch.post.it.evoting.evotinglibraries.domain.mixnet.SetupComponentPublicKeysPayload;
import ch.post.it.evoting.evotinglibraries.domain.signature.Alias;
import ch.post.it.evoting.evotinglibraries.domain.signature.CryptoPrimitivesSignature;
import ch.post.it.evoting.evotinglibraries.protocol.algorithms.channelsecurity.XMLSignatureService;
import ch.post.it.evoting.verifier.backend.tools.ElectionDataExtractionService;
import ch.post.it.evoting.verifier.protocol.authenticity.DatasetSignatureFactory;
import ch.post.it.evoting.verifier.protocol.setup.authenticity.VerifySignatureCantonConfigService;
import ch.post.it.evoting.verifier.protocol.setup.authenticity.VerifySignatureControlComponentPublicKeysService;
import ch.post.it.evoting.verifier.protocol.setup.authenticity.VerifySignatureElectionEventContextService;
import ch.post.it.evoting.verifier.protocol.setup.authenticity.VerifySignatureSetupComponentPublicKeysService;
import ch.post.it.evoting.verifier.protocol.setup.authenticity.VerifySignatureSetupComponentTallyDataService;
import ch.post.it.evoting.verifier.protocol.tally.TallyVerificationTest;

@DisplayName("VerifySignatureSetupService with")
class VerifySignatureSetupServiceTest extends TallyVerificationTest {

	private KeyStore keyStoreMock;
	private ElectionDataExtractionService electionDataExtractionServiceMock;

	@BeforeEach
	void setUp() {
		keyStoreMock = spy(new DatasetSignatureFactory().getKeystore());
		electionDataExtractionServiceMock = spy(electionDataExtractionService);
		final VerifySignatureCantonConfigService verifySignatureCantonConfigService = new VerifySignatureCantonConfigService(
				resultPublisherServiceMock, electionDataExtractionServiceMock, new XMLSignatureService(), keyStoreMock);
		final VerifySignatureSetupComponentPublicKeysService verifySignatureSetupComponentPublicKeysService = new VerifySignatureSetupComponentPublicKeysService(
				resultPublisherServiceMock, electionDataExtractionServiceMock, datasetSignatureVerification);
		final VerifySignatureControlComponentPublicKeysService verifySignatureControlComponentPublicKeysService = new VerifySignatureControlComponentPublicKeysService(
				resultPublisherServiceMock, electionDataExtractionServiceMock, datasetSignatureVerification);
		final VerifySignatureSetupComponentTallyDataService verifySignatureSetupComponentTallyDataService = new VerifySignatureSetupComponentTallyDataService(
				resultPublisherServiceMock, electionDataExtractionServiceMock, datasetSignatureVerification);
		final VerifySignatureElectionEventContextService verifySignatureElectionEventContextService = new VerifySignatureElectionEventContextService(
				resultPublisherServiceMock, electionDataExtractionServiceMock, datasetSignatureVerification);
		verification = new VerifySignatureSetupService(resultPublisherServiceMock, verifySignatureCantonConfigService,
				verifySignatureSetupComponentPublicKeysService, verifySignatureControlComponentPublicKeysService,
				verifySignatureSetupComponentTallyDataService, verifySignatureElectionEventContextService);
	}

	@Test
	@DisplayName("valid setup dataset signatures is successful")
	void testOK() {
		assertTrue(((VerifySignatureSetupService) verification).verifySignatureSetup(datasetPath));
	}

	@Test
	@DisplayName("wrong canton config verification key fails")
	void testSignatureCantonConfigNOK() throws NoSuchAlgorithmException, KeyStoreException {
		final Certificate certificateMock = mock(Certificate.class);
		final KeyPairGenerator keyPairGenerator = KeyPairGenerator.getInstance("RSA");
		keyPairGenerator.initialize(3072);
		final KeyPair keyPair = keyPairGenerator.generateKeyPair();
		doReturn(keyPair.getPublic()).when(certificateMock).getPublicKey();
		doReturn(certificateMock).when(keyStoreMock).getCertificate(any());

		assertFalse(((VerifySignatureSetupService) verification).verifySignatureSetup(datasetPath));
	}

	@Test
	@DisplayName("invalid setup component public keys payload signature fails")
	void testSignatureSetupComponentPublicKeysNOK() throws SignatureException {
		final SetupComponentPublicKeysPayload setupComponentPublicKeysPayload = electionDataExtractionService.getSetupComponentPublicKeysPayload(
				datasetPath);
		final CryptoPrimitivesSignature dummySignature = datasetSignatureFactory.getDummySignature(setupComponentPublicKeysPayload,
				ChannelSecurityContextData.setupComponentPublicKeys(setupComponentPublicKeysPayload.getElectionEventId()),
				Alias.SDM_CONFIG);
		setupComponentPublicKeysPayload.setSignature(dummySignature);
		doReturn(setupComponentPublicKeysPayload).when(electionDataExtractionServiceMock).getSetupComponentPublicKeysPayload(any());

		assertFalse(((VerifySignatureSetupService) verification).verifySignatureSetup(datasetPath));
	}

	@Test
	@DisplayName("invalid control component public keys payload signature fails")
	void testSignatureControlComponentPublicKeysNOK() throws SignatureException {
		final List<ControlComponentPublicKeysPayload> controlComponentPublicKeysPayloads = new ArrayList<>(
				electionDataExtractionService.getControlComponentPublicKeysPayloads(datasetPath).toList());
		final ControlComponentPublicKeysPayload controlComponentPublicKeysPayload = controlComponentPublicKeysPayloads.removeFirst();
		final int nodeId = controlComponentPublicKeysPayload.getControlComponentPublicKeys().nodeId();
		final CryptoPrimitivesSignature dummySignature = datasetSignatureFactory.getDummySignature(controlComponentPublicKeysPayload,
				ChannelSecurityContextData.controlComponentPublicKeys(nodeId, controlComponentPublicKeysPayload.getElectionEventId()),
				Alias.getControlComponentByNodeId(nodeId));
		controlComponentPublicKeysPayload.setSignature(dummySignature);
		controlComponentPublicKeysPayloads.add(controlComponentPublicKeysPayload);
		doReturn(controlComponentPublicKeysPayloads.stream()).when(electionDataExtractionServiceMock).getControlComponentPublicKeysPayloads(any());

		assertFalse(((VerifySignatureSetupService) verification).verifySignatureSetup(datasetPath));
	}

	@Test
	@DisplayName("invalid setup component tally data payload signature fails")
	void testSignatureSetupComponentTallyDataNOK() throws SignatureException {
		final List<SetupComponentTallyDataPayload> setupComponentTallyDataPayloads = new ArrayList<>(
				electionDataExtractionService.getSetupComponentTallyDataPayloads(datasetPath).toList());
		final SetupComponentTallyDataPayload setupComponentTallyDataPayload = setupComponentTallyDataPayloads.removeFirst();
		final CryptoPrimitivesSignature dummySignature = datasetSignatureFactory.getDummySignature(setupComponentTallyDataPayload,
				ChannelSecurityContextData.setupComponentTallyData(setupComponentTallyDataPayload.getElectionEventId(),
						setupComponentTallyDataPayload.getVerificationCardSetId()),
				Alias.SDM_CONFIG);
		setupComponentTallyDataPayload.setSignature(dummySignature);
		setupComponentTallyDataPayloads.add(setupComponentTallyDataPayload);
		doReturn(setupComponentTallyDataPayloads.stream()).when(electionDataExtractionServiceMock).getSetupComponentTallyDataPayloads(any());

		assertFalse(((VerifySignatureSetupService) verification).verifySignatureSetup(datasetPath));
	}

	@Test
	@DisplayName("invalid election event context payload signature fails")
	void testSignatureElectionEventContextNOK() throws SignatureException {
		final ElectionEventContextPayload electionEventContextPayload = electionDataExtractionService.getElectionEventContextPayload(datasetPath);
		final CryptoPrimitivesSignature dummySignature = datasetSignatureFactory.getDummySignature(electionEventContextPayload,
				ChannelSecurityContextData.electionEventContext(electionEventContextPayload.getElectionEventContext().electionEventId()),
				Alias.SDM_CONFIG);
		electionEventContextPayload.setSignature(dummySignature);
		doReturn(electionEventContextPayload).when(electionDataExtractionServiceMock).getElectionEventContextPayload(any());

		assertFalse(((VerifySignatureSetupService) verification).verifySignatureSetup(datasetPath));
	}
}
