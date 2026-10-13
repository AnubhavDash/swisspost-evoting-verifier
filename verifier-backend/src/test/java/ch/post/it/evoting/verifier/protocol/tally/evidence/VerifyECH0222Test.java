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

import static ch.post.it.evoting.cryptoprimitives.collection.ImmutableMap.toImmutableMap;
import static ch.post.it.evoting.evotinglibraries.xml.XsdConstants.TALLY_COMPONENT_ECH_0222;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.stream.IntStream;

import javax.xml.crypto.dsig.XMLSignature;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

import com.google.common.collect.MoreCollectors;

import ch.ech.xmlns.ech_0222._3.Delivery;
import ch.ech.xmlns.ech_0222._3.ReportingBodyType;
import ch.post.it.evoting.cryptoprimitives.collection.ImmutableMap;
import ch.post.it.evoting.evotinglibraries.domain.configuration.SetupComponentTallyDataPayload;
import ch.post.it.evoting.evotinglibraries.domain.mapper.DomainJsonMapper;
import ch.post.it.evoting.evotinglibraries.domain.mixnet.ElectionEventContextPayload;
import ch.post.it.evoting.evotinglibraries.domain.tally.TallyComponentVotesPayload;
import ch.post.it.evoting.evotinglibraries.protocol.algorithms.channelsecurity.XMLSignatureService;
import ch.post.it.evoting.evotinglibraries.xml.XmlFileRepository;
import ch.post.it.evoting.evotinglibraries.xml.xmlns.evotingconfig.AuthorizationType;
import ch.post.it.evoting.evotinglibraries.xml.xmlns.evotingconfig.Configuration;
import ch.post.it.evoting.verifier.backend.tools.ElectionDataExtractionService;
import ch.post.it.evoting.verifier.backend.tools.path.PathService;

import tools.jackson.databind.json.JsonMapper;

@DisplayName("VerifyECH0222")
class VerifyECH0222Test {

	private static final String DATASET_LOCATION = "datasets/D3";
	private static final String ECH_0222_NAMESPACE_URI = "http://www.ech.ch/xmlns/eCH-0222/3";
	private static final String ECH_0058_NAMESPACE_URI = "http://www.ech.ch/xmlns/eCH-0058/5";

	private static VerifyECH0222 verifyECH0222;
	private static ElectionDataExtractionService electionDataExtractionService;
	private static XmlFileRepository<Delivery> ech0222XmlFileRepository;
	private static Path datasetPath;

	@BeforeAll
	static void setUpAll() throws URISyntaxException {
		final JsonMapper jsonMapper = DomainJsonMapper.getNewInstance();
		final PathService pathService = new PathService();
		ech0222XmlFileRepository = new XmlFileRepository<>();
		final XmlFileRepository<Configuration> configurationXmlFileRepository = new XmlFileRepository<>();
		electionDataExtractionService = new ElectionDataExtractionService(pathService, jsonMapper, ech0222XmlFileRepository,
				configurationXmlFileRepository);
		verifyECH0222 = new VerifyECH0222(new XMLSignatureService(), ech0222XmlFileRepository);
		datasetPath = Path.of(VerifyECH0222Test.class.getClassLoader().getResource(DATASET_LOCATION).toURI());
	}

	private static ImmutableMap<AuthorizationType, TallyComponentVotesPayload> votesPerAuthorization(final Configuration cantonConfig) {
		final ElectionEventContextPayload electionEventContextPayload = electionDataExtractionService.getElectionEventContextPayload(datasetPath);

		record TallyComponentVotesTuple(AuthorizationType authorization, TallyComponentVotesPayload payload) {
		}

		return electionEventContextPayload.getElectionEventContext().verificationCardSetContexts().stream()
				.map(verificationCardSetContext -> {
					final String ballotBoxId = verificationCardSetContext.getBallotBoxId();
					final String verificationCardSetId = verificationCardSetContext.getVerificationCardSetId();

					final SetupComponentTallyDataPayload setupComponentTallyDataPayload = electionDataExtractionService.getSetupComponentTallyDataPayload(
							datasetPath, verificationCardSetId);
					final String ballotBoxDefaultTitle = setupComponentTallyDataPayload.getBallotBoxDefaultTitle();

					final AuthorizationType authorization = cantonConfig.getAuthorizations()
							.getAuthorization().stream()
							.filter(authorizationType -> authorizationType.getAuthorizationName().equals(ballotBoxDefaultTitle))
							.collect(MoreCollectors.onlyElement());

					final TallyComponentVotesPayload tallyComponentVotesPayload = electionDataExtractionService.getTallyComponentVotesPayload(
							datasetPath, ballotBoxId);

					return new TallyComponentVotesTuple(authorization, tallyComponentVotesPayload);
				})
				.collect(toImmutableMap(TallyComponentVotesTuple::authorization, TallyComponentVotesTuple::payload));
	}

	@Nested
	@DisplayName("verifyECH0222 with")
	class VerifyECH0222MethodTest {

		private Configuration cantonConfig;
		private ImmutableMap<AuthorizationType, TallyComponentVotesPayload> votesPerAuthorization;

		@BeforeEach
		void setUp() {
			cantonConfig = electionDataExtractionService.getCantonConfig(datasetPath);
			votesPerAuthorization = votesPerAuthorization(cantonConfig);
		}

		@Test
		@DisplayName("null parameter throws NullPointerException")
		void nullParams() {
			assertThrowsExactly(NullPointerException.class, () -> verifyECH0222.verifyECH0222(null));
		}

		@Test
		@DisplayName("an eCH-0222 consistent with the decoded votes returns true")
		void consistentEch0222ReturnsTrue() {
			final Delivery tallyComponentEch0222 = electionDataExtractionService.getTallyComponentEch0222(datasetPath);
			final VerifyECH0222Input input = new VerifyECH0222Input.Builder()
					.setCantonConfig(cantonConfig)
					.setTallyComponentEch0222(tallyComponentEch0222)
					.setTallyControlComponentVotesPerAuthorizationName(votesPerAuthorization)
					.build();

			assertTrue(verifyECH0222.verifyECH0222(input));
		}

		@Test
		@DisplayName("an eCH-0222 whose rawDataDelivery was tampered returns false")
		void tamperedEch0222ReturnsFalse() {
			final Delivery tallyComponentEch0222 = electionDataExtractionService.getTallyComponentEch0222(datasetPath);
			final ReportingBodyType reportingBody = tallyComponentEch0222.getRawDataDelivery().getReportingBody();
			reportingBody.setReportingBodyIdentification(reportingBody.getReportingBodyIdentification() + "-tampered");
			final VerifyECH0222Input input = new VerifyECH0222Input.Builder()
					.setCantonConfig(cantonConfig)
					.setTallyComponentEch0222(tallyComponentEch0222)
					.setTallyControlComponentVotesPerAuthorizationName(votesPerAuthorization)
					.build();

			assertFalse(verifyECH0222.verifyECH0222(input));
		}

		@DisplayName("a digest value copied into the deliveryHeader of a tampered eCH-0222 is ignored and returns false")
		@ParameterizedTest(name = "with the digest value in the deliveryHeader {0}")
		@EnumSource(DeliveryHeaderDigestLocation.class)
		void tamperedEch0222WithDigestValueCopiedToDeliveryHeaderReturnsFalse(final DeliveryHeaderDigestLocation location)
				throws ParserConfigurationException, SAXException, IOException, TransformerException {
			final Delivery tallyComponentEch0222 = deliveryWithRawDataDeliveryDigestCopiedToHeader(location);
			final ReportingBodyType reportingBody = tallyComponentEch0222.getRawDataDelivery().getReportingBody();
			reportingBody.setReportingBodyIdentification(reportingBody.getReportingBodyIdentification() + "-tampered");
			assertTrue(deliveryHeaderContainsDigestValue(tallyComponentEch0222));

			final VerifyECH0222Input input = new VerifyECH0222Input.Builder()
					.setCantonConfig(cantonConfig)
					.setTallyComponentEch0222(tallyComponentEch0222)
					.setTallyControlComponentVotesPerAuthorizationName(votesPerAuthorization)
					.build();

			assertFalse(verifyECH0222.verifyECH0222(input));
		}
	}

	private enum DeliveryHeaderDigestLocation {
		ATTACHMENT {
			@Override
			void copyDigestToHeader(final Element deliveryHeader, final String digest) {
				final Element attachment = digestValueContainer(deliveryHeader, "eCH-0058:attachment", digest);
				deliveryHeader.insertBefore(attachment, childElement(deliveryHeader, ECH_0058_NAMESPACE_URI, "testDeliveryFlag"));
			}
		},
		EXTENSION {
			@Override
			void copyDigestToHeader(final Element deliveryHeader, final String digest) {
				deliveryHeader.appendChild(digestValueContainer(deliveryHeader, "eCH-0058:extension", digest));
			}
		};

		abstract void copyDigestToHeader(Element deliveryHeader, String digest);
	}

	private static Delivery deliveryWithRawDataDeliveryDigestCopiedToHeader(final DeliveryHeaderDigestLocation location)
			throws ParserConfigurationException, SAXException, IOException, TransformerException {
		final Path ech0222Path = electionDataExtractionService.getTallyComponentEch0222Path(datasetPath);
		final Document document = parseXml(ech0222Path);
		final Element rawDataDelivery = childElement(document.getDocumentElement(), ECH_0222_NAMESPACE_URI, "rawDataDelivery");
		final String rawDataDeliveryDigest = rawDataDelivery.getElementsByTagNameNS(XMLSignature.XMLNS, "DigestValue").item(0).getTextContent();
		location.copyDigestToHeader(childElement(document.getDocumentElement(), ECH_0222_NAMESPACE_URI, "deliveryHeader"), rawDataDeliveryDigest);
		return ech0222XmlFileRepository.read(new ByteArrayInputStream(serializeXml(document)), TALLY_COMPONENT_ECH_0222, Delivery.class);
	}

	private static Document parseXml(final Path path) throws ParserConfigurationException, SAXException, IOException {
		final DocumentBuilderFactory documentBuilderFactory = DocumentBuilderFactory.newInstance();
		documentBuilderFactory.setNamespaceAware(true);
		documentBuilderFactory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
		return documentBuilderFactory.newDocumentBuilder().parse(path.toFile());
	}

	private static byte[] serializeXml(final Document document) throws TransformerException {
		final ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
		TransformerFactory.newInstance().newTransformer().transform(new DOMSource(document), new StreamResult(outputStream));
		return outputStream.toByteArray();
	}

	private static Element digestValueContainer(final Element deliveryHeader, final String containerQualifiedName, final String digest) {
		final Document document = deliveryHeader.getOwnerDocument();
		final Element container = document.createElementNS(ECH_0058_NAMESPACE_URI, containerQualifiedName);
		final Element digestValue = document.createElementNS(XMLSignature.XMLNS, "ds:DigestValue");
		digestValue.setTextContent(digest);
		container.appendChild(digestValue);
		return container;
	}

	private static Element childElement(final Element parent, final String namespaceUri, final String localName) {
		final NodeList children = parent.getChildNodes();
		return IntStream.range(0, children.getLength())
				.mapToObj(children::item)
				.filter(Element.class::isInstance)
				.map(Element.class::cast)
				.filter(element -> namespaceUri.equals(element.getNamespaceURI()) && localName.equals(element.getLocalName()))
				.collect(MoreCollectors.onlyElement());
	}

	private static boolean deliveryHeaderContainsDigestValue(final Delivery delivery) {
		final ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
		ech0222XmlFileRepository.write(outputStream, delivery, TALLY_COMPONENT_ECH_0222);
		final String xml = outputStream.toString(StandardCharsets.UTF_8);
		final int rawDataDeliveryStart = xml.indexOf("rawDataDelivery");
		return rawDataDeliveryStart > 0 && xml.substring(0, rawDataDeliveryStart).contains("DigestValue");
	}
}
