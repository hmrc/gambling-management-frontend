/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package base

import com.typesafe.config.ConfigFactory
import config.AppConfig
import controllers.actions.*
import models.{BusinessDetails, UserAnswers}
import pages.{AgentClientsPage, BusinessDetailsPage}
import org.apache.pekko.actor.ActorSystem
import org.apache.pekko.stream.Materializer
import org.scalamock.scalatest.MockFactory
import org.scalatest.concurrent.{IntegrationPatience, ScalaFutures}
import org.scalatest.freespec.AnyFreeSpec
import org.scalatest.matchers.must.Matchers
import org.scalatest.{OptionValues, TryValues}
import play.api.{Application, Configuration}
import play.api.i18n.{Messages, MessagesApi}
import play.api.inject.bind
import play.api.inject.guice.GuiceApplicationBuilder
import play.api.test.FakeRequest
import play.api.test.Helpers.stubControllerComponents
import repositories.SessionRepository
import uk.gov.hmrc.auth.core.*
import uk.gov.hmrc.auth.core.retrieve.~

import scala.concurrent.Future

trait SpecBase
    extends AnyFreeSpec
    with Matchers
    with TryValues
    with OptionValues
    with ScalaFutures
    with IntegrationPatience
    with MockFactory {

  implicit val actorSystem: ActorSystem = ActorSystem("unit-tests")
  implicit val mat: Materializer        = Materializer.createMaterializer(actorSystem)

  val userAnswersId: String = "id"

  def emptyUserAnswers: UserAnswers = UserAnswers(userAnswersId)

  def agentUserAnswersWithNoClients: UserAnswers = emptyUserAnswers.set(AgentClientsPage, Nil).success.value

  def agentUserAnswersWithBusinessDetails: UserAnswers =
    agentUserAnswersWithNoClients
      .set(BusinessDetailsPage, BusinessDetails(None, None, None, None, None, None, None, None))
      .success
      .value

  def messages(app: Application): Messages = app.injector.instanceOf[MessagesApi].preferred(FakeRequest())

  protected def applicationBuilder(
    userAnswers: Option[UserAnswers] = None,
    mgdRegNum: String = "id",
    isAgent: Boolean = false
  ): GuiceApplicationBuilder =
    new GuiceApplicationBuilder()
      .overrides(
        bind[DataRequiredAction].to[DataRequiredActionImpl],
        bind[BusinessDetailsRequiredAction].to[BusinessDetailsRequiredActionImpl],
        bind[AuthorisedAction].toInstance(
          if (isAgent)
            new FakeAgentIdentifierAction(stubControllerComponents().parsers)
          else
            new FakeIdentifierAction(
              stubControllerComponents().parsers,
              mgdRegNum
            )
        ),
        bind[AgentOnlyAction].to[FakeAgentOnlyAction],
        bind[DataRetrievalAction].toInstance(new FakeDataRetrievalAction(userAnswers))
      )

  private def organisationRetrieval: Option[String] ~ Option[AffinityGroup] ~ Enrolments =
    new ~(
      new ~(Option("internal-id"), Option(AffinityGroup.Organisation)),
      Enrolments(Set(Enrolment("HMRC-MGD-ORG", Seq(EnrolmentIdentifier("HMRCMGDRN", "1234567890")), "Activated")))
    )

  protected def organisationDeniedApplicationBuilder(userAnswers: Option[UserAnswers] = None): GuiceApplicationBuilder =
    new GuiceApplicationBuilder()
      .overrides(
        bind[DataRequiredAction].to[DataRequiredActionImpl],
        bind[BusinessDetailsRequiredAction].to[BusinessDetailsRequiredActionImpl],
        bind[AuthorisedAction].to[FakeIdentifierAction],
        bind[AgentOnlyAction].to[DefaultAgentOnlyAction],
        bind[DataRetrievalAction].toInstance(new FakeDataRetrievalAction(userAnswers)),
        bind[AuthConnector].toInstance(new StubAuthConnector(Future.successful(organisationRetrieval)))
      )

  protected val testAppConfig = new AppConfig(
    Configuration(ConfigFactory.parseString("""
                                              |host = "http://localhost:9000"
                                              | mongodb {
                                              |  timeToLiveInSeconds = 900
                                              | }
                                              | urls {
                                              |  variationsFrontend = "http://foo.com/variations"
                                              |  makePayment = "http://foo.com/pay"
                                              |  landpFrontend = "http://foo.com/landp"
                                              |  filingFrontend = "http://foo.com/filing"
                                              |  login = "http://foo.com/login"
                                              |  loginContinue = "http://foo.com/bar"
                                              |  signOut = "http://foo.com/sign-out"
                                              |  homePageUrl = "http://foo.com/home"
                                              |  accessibilityStatementUrl = "http://foo.com/accessibility-statement"
                                              |  betaFeedbackUrl = "http://foo.com/beta-feedback"
                                              |  researchUrl = "http://foo.com/research"
                                              |  organisationUrl = "http://foo.com/organisation"
                                              | }
                                              |  timeout-dialog {
                                              |   timeout   = 10
                                              |   countdown = 5
                                              | }
                                              | client-list-check {
                                              |  poll {
                                              |   interval-seconds = 5
                                              |   max-wait-seconds = 45
                                              |  }
                                              | }
                                              | contact-frontend {
                                              |  host      = "http://localhost:9250"
                                              |  serviceId = "gambling-management-frontend"
                                              |}
                                              |
                                              |address-lookup {
                                              |  home-nav-href = "http://manage-gambling-tax/manage-your-machine-games-duty/home"
                                              |  deskpro-service-name = "gambling-management-frontend"
                                              |  timeout-amount = 900
                                              |  timeout-url = "http://localhost:9000/manage-gambling-tax/manage-your-machine-games-duty/there-is-a-problem"
                                              |  timeout-keep-alive-url = "http://localhost:9000/manage-gambling-tax/refresh-session"
                                              |}
                                              |
                                              |microservice {
                                              |    services {
                                              |      auth {
                                              |        protocol = http
                                              |        host     = localhost
                                              |        port     = 8500
                                              |      }
                                              |
                                              |      feedback-frontend {
                                              |        protocol = http
                                              |        host     = localhost
                                              |        port     = 9514
                                              |      }
                                              |
                                              |     address-lookup-frontend {
                                              |        protocol = "http"
                                              |        host     = "localhost"
                                              |        port     = 9028
                                              |     }
                                              |
                                              |     accessibility-statement {
                                              |        protocol = "http"
                                              |        host     = "localhost"
                                              |        port     = 12346
                                              |     }
                                              |    }
                                              |}
                                              |features {
                                              |  welsh-translation: false
                                              |}
                                              |""".stripMargin))
  )

  def normalize(html: String): String =
    html
      .replaceAll(""" nonce="[^"]*"""", "")
      .replaceAll("""csrfToken" value="[^"]*"""", """csrfToken" value="ignore"""")
      .replaceAll("""<script\s+>""", "<script>")
      .replaceAll(""""\s+>""", "\">")
      .replaceAll(""">\s+<""", "><")
      .replaceAll("""\s+""", " ")
      .trim

}
