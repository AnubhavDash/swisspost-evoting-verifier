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
package ch.post.it.evoting.verifier.backend;

import static com.tngtech.archunit.base.DescribedPredicate.not;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.belongToAnyOf;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAnyPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.springframework.stereotype.Controller;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.RestController;

import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import ch.post.it.evoting.verifier.protocol.setup.authenticity.VerifySignatureCantonConfigService;
import ch.post.it.evoting.verifier.protocol.setup.authenticity.VerifySignatureControlComponentPublicKeysService;
import ch.post.it.evoting.verifier.protocol.setup.authenticity.VerifySignatureElectionEventContextService;
import ch.post.it.evoting.verifier.protocol.setup.authenticity.VerifySignatureSetupComponentPublicKeysService;
import ch.post.it.evoting.verifier.protocol.setup.authenticity.VerifySignatureSetupComponentTallyDataService;

@AnalyzeClasses(packages = "ch.post.it.evoting.verifier")
class ArchitectureTest {

	@ArchTest
	static final ArchRule noClassesShouldCallLocalDateNow = noClasses().should().callMethod(LocalDate.class, "now");

	@ArchTest
	static final ArchRule noClassesShouldCallLocalDateTimeNow = noClasses().should().callMethod(LocalDateTime.class, "now");

	@ArchTest
	static final ArchRule controllersAreWellAnnotated = classes().that()
			.haveNameMatching(".*Controller")
			.should()
			.beAnnotatedWith(RestController.class)
			.orShould()
			.beAnnotatedWith(Controller.class);

	@ArchTest
	static final ArchRule classesThatAreNotControllersAreWellAnnotated = classes().that()
			.haveNameNotMatching(".*Controller")
			.should()
			.notBeAnnotatedWith(RestController.class)
			.andShould()
			.notBeAnnotatedWith(Controller.class);

	@ArchTest
	static final ArchRule servicesAreWellAnnotated = classes().that()
			.haveNameMatching(".*Service")
			.should()
			.beAnnotatedWith(Service.class);

	@ArchTest
	static final ArchRule classesThatAreNotServicesAreWellAnnotated = classes().that()
			.haveNameNotMatching(".*Service")
			.should()
			.notBeAnnotatedWith(Service.class);

	@ArchTest
	static final ArchRule noCyclesInBackend = slices()
			.matching("..(backend).(*)..")
			.namingSlices("$2 of $1")
			.should()
			.beFreeOfCycles();

	@ArchTest
	static final ArchRule noCyclesInProtocol = slices()
			.matching("..(protocol).(*)..")
			.namingSlices("$2 of $1")
			.should()
			.beFreeOfCycles();

	@ArchTest
	static final ArchRule noCyclesInSetup = slices()
			.matching("..(setup).(*)..")
			.namingSlices("$2 of $1")
			.should()
			.beFreeOfCycles();

	@ArchTest
	static final ArchRule noCyclesInTally = slices()
			.matching("..(tally).(*)..")
			.namingSlices("$2 of $1")
			.should()
			.beFreeOfCycles();

	@ArchTest
	static final ArchRule noDependenciesFromSetupPackage = noClasses().that()
			.resideInAPackage("ch.post.it.evoting.verifier.protocol.setup..")
			.should()
			.dependOnClassesThat()
			.resideInAnyPackage("ch.post.it.evoting.verifier.protocol.tally..");

	@ArchTest
	static final ArchRule noDependenciesFromTallyPackage = noClasses().that()
			.resideInAPackage("ch.post.it.evoting.verifier.protocol.tally..")
			.should()
			.dependOnClassesThat(resideInAnyPackage("ch.post.it.evoting.verifier.protocol.setup..")
					// Exception for the VerifyTally verification 07.06 VerifySignatureSetup that re-verifies the authenticity of the context dataset.
					.and(not(belongToAnyOf(
							VerifySignatureCantonConfigService.class,
							VerifySignatureSetupComponentPublicKeysService.class,
							VerifySignatureControlComponentPublicKeysService.class,
							VerifySignatureSetupComponentTallyDataService.class,
							VerifySignatureElectionEventContextService.class))));
}
