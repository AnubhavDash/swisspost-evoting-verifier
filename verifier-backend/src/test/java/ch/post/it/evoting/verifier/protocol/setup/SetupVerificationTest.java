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
package ch.post.it.evoting.verifier.protocol.setup;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;

import java.net.URISyntaxException;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import ch.ech.xmlns.ech_0222._3.Delivery;
import ch.post.it.evoting.cryptoprimitives.signing.SignatureVerification;
import ch.post.it.evoting.evotinglibraries.domain.mapper.DomainJsonMapper;
import ch.post.it.evoting.evotinglibraries.protocol.algorithms.channelsecurity.XMLSignatureService;
import ch.post.it.evoting.evotinglibraries.xml.XmlFileRepository;
import ch.post.it.evoting.evotinglibraries.xml.xmlns.evotingconfig.Configuration;
import ch.post.it.evoting.verifier.backend.AbstractVerificationService;
import ch.post.it.evoting.verifier.backend.VerificationDefinition;
import ch.post.it.evoting.verifier.backend.processor.ResultPublisherService;
import ch.post.it.evoting.verifier.backend.tools.ElectionDataExtractionService;
import ch.post.it.evoting.verifier.backend.tools.path.PathService;
import ch.post.it.evoting.verifier.protocol.authenticity.DatasetSignatureFactory;

import tools.jackson.databind.json.JsonMapper;

public abstract class SetupVerificationTest {

	private static final String DATASET_LOCATION = "datasets/D2";

	protected static DatasetSignatureFactory datasetSignatureFactory;
	protected static SignatureVerification datasetSignatureVerification;
	protected static AbstractVerificationService verification;
	protected static Path datasetPath;
	protected static PathService pathService;
	protected static ResultPublisherService resultPublisherServiceMock;
	protected static JsonMapper jsonMapper;
	protected static XMLSignatureService xmlSignatureService;
	protected static XmlFileRepository<Delivery> ech0222XmlFileRepository;
	protected static XmlFileRepository<Configuration> configurationXmlFileRepository;
	protected static ElectionDataExtractionService electionDataExtractionService;

	@BeforeAll
	static void baseSetUpAll() throws URISyntaxException {
		pathService = new PathService();
		resultPublisherServiceMock = mock(ResultPublisherService.class);
		jsonMapper = DomainJsonMapper.getNewInstance();
		datasetPath = Path.of(SetupVerificationTest.class.getClassLoader().getResource(DATASET_LOCATION).toURI());
		datasetSignatureFactory = new DatasetSignatureFactory();
		datasetSignatureVerification = datasetSignatureFactory.getSignatureVerification();
		ech0222XmlFileRepository = new XmlFileRepository<>();
		xmlSignatureService = new XMLSignatureService();
		configurationXmlFileRepository = new XmlFileRepository<>();
		electionDataExtractionService = new ElectionDataExtractionService(pathService, jsonMapper,
				ech0222XmlFileRepository, configurationXmlFileRepository);
	}

	@BeforeEach
	void baseSetUp() {
		reset(resultPublisherServiceMock);
	}

	@Test
	@DisplayName("verification definition containing the minimum required fields is successful")
	public void verificationDefinitionTestOK() {
		assertNotNull(verification);

		final VerificationDefinition verificationDefinition = verification.getVerificationDefinition();
		// Minimum required definition
		assertNotNull(verificationDefinition);
		assertEquals(SetupVerificationSuite.BLOCK_NAME, verificationDefinition.getBlock());
		assertNotNull(verificationDefinition.getCategory());
		assertNotNull(verificationDefinition.getName());
		assertNotNull(verificationDefinition.getDescription());
		assertFalse(verificationDefinition.getVerifierEvents().isEmpty());
	}
}
