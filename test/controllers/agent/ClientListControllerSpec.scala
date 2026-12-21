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

package controllers.agent

import base.SpecBase
import controllers.actions.{DataRequiredActionImpl, FakeAgentIdentifierAction, FakeDataRetrievalAction, PassThroughClientListCheckAction}
import controllers.routes
import forms.agent.ClientSearchFormProvider
import models.UserAnswers
import pages.AgentClientsPage
import models.agent.*
import models.agent.AgentClientUtil.clientsList
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.when
import play.api.i18n.Messages
import play.api.inject.bind
import play.api.mvc.PlayBodyParsers
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import services.{GamblingService, ManageService}
import uk.gov.hmrc.http.HeaderCarrier
import views.html.agent.ClientListView

import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.Future

class ClientListControllerSpec extends SpecBase {

  private val app             = applicationBuilder().build()
  private val mcc             = app.injector.instanceOf[play.api.mvc.MessagesControllerComponents]
  private val bodyParsers     = app.injector.instanceOf[PlayBodyParsers]
  private val view            = app.injector.instanceOf[ClientListView]
  private val clientListCheck = new PassThroughClientListCheckAction()

  private class StubManageService(clients: List[AgentClient]) extends ManageService(null, null) {

    override def resolveAndStoreAgentClients(ua: UserAnswers)(using
      HeaderCarrier
    ): Future[(List[AgentClient], UserAnswers)] = Future.successful((clients, ua))
  }

  private def controller(clients: List[AgentClient], userAnswers: Option[UserAnswers]) =
    new ClientListController(
      mcc.messagesApi,
      new FakeAgentIdentifierAction(bodyParsers),
      clientListCheck,
      new FakeDataRetrievalAction(userAnswers),
      new DataRequiredActionImpl(),
      new StubManageService(clients),
      new ClientSearchFormProvider(),
      mcc,
      view
    )

  private def createClients(count: Int): List[AgentClient] =
    (1 to count).map { i =>
      AgentClient(
        regime = "MGD",
        regNumber = f"XVM$i%011d",
        clientName = Some(f"Test Client $i%02d"),
        agentOwnRef = Some(s"REF$i")
      )
    }.toList

  "onPageLoad" - {

    "renders the client list when clients are returned" in {
      val result = controller(clientsList, Some(emptyUserAnswers)).onPageLoad()(FakeRequest())
      status(result) mustBe OK
      contentAsString(result) must include("ABC Ltd")
    }

    "redirects to manage your details when the list is Nil" in {
      val result = controller(Nil, Some(emptyUserAnswers)).onPageLoad()(FakeRequest())
      status(result) mustBe SEE_OTHER
      redirectLocation(result).value mustBe controllers.agent.routes.ManageYourDetailsController.onPageLoad().url
    }

    "display only 10 clients on the first page" in {
      val result = controller(createClients(15), Some(emptyUserAnswers)).onPageLoad()(
        FakeRequest("GET", "/agent/client-list?page=1")
      )

      status(result) mustBe OK

      val doc = org.jsoup.Jsoup.parse(contentAsString(result))
      doc.select("tbody tr").size mustBe 10
      doc.select("tbody").text must include("Test Client 01")
      doc.select("tbody").text must include("Test Client 10")
      doc.select("tbody").text must include("Test Client 11")
      doc.select("tbody").text must not include "Test Client 05"
    }

    "display remaining clients on the second page" in {
      val result = controller(createClients(15), Some(emptyUserAnswers)).onPageLoad()(
        FakeRequest("GET", "/agent/client-list?page=2")
      )

      status(result) mustBe OK
      val doc = org.jsoup.Jsoup.parse(contentAsString(result))
      doc.select("tbody tr").size mustBe 5
      doc.select("tbody").text must include("Test Client 05")
      doc.select("tbody").text must include("Test Client 09")
      doc.select("tbody").text must not include "Test Client 01"
      doc.select("tbody").text must not include "Test Client 11"
    }

    "display all clients when fewer than 10 exist" in {
      val result =
        controller(clientsList, Some(emptyUserAnswers)).onPageLoad()(FakeRequest("GET", "/agent/client-list"))

      status(result) mustBe OK

      val body = contentAsString(result)

      body must include("ABC Ltd")
      body must include("XYZ Builders")
      body must include("Betelgeuse Construction 3")
      body must include("Heritage Contractors 4")
    }

    "filter clients by partial client name" in {
      val result = controller(clientsList, Some(emptyUserAnswers))
        .onPageLoad()(FakeRequest("GET", "/agent/client-list?search=ABC"))

      status(result) mustBe OK

      val body = contentAsString(result)

      body must include("ABC Ltd")
      body must not include "XYZ Builders"
    }

    "filter clients by partial agent own reference" in {
      val result = controller(clientsList, Some(emptyUserAnswers)).onPageLoad()(
        FakeRequest("GET", "/agent/client-list?search=UP3")
      )

      status(result) mustBe OK

      val body = contentAsString(result)
      body must include("Betelgeuse Construction 3")
      body must not include "ABC Ltd"
    }

    "filter clients using a full registration number" in {
      val result = controller(clientsList, Some(emptyUserAnswers)).onPageLoad()(
        FakeRequest("GET", "/agent/client-list?search=XVM00000001001")
      )

      status(result) mustBe OK

      val body = contentAsString(result)
      body must include("ABC Ltd")
      body must not include "XYZ Builders"
    }

    "not match a partial registration number" in {
      val result = controller(clientsList, Some(emptyUserAnswers)).onPageLoad()(
        FakeRequest("GET", "/agent/client-list?search=XVM000")
      )

      status(result) mustBe SEE_OTHER
      redirectLocation(result).value mustBe
        controllers.agent.routes.NoResultsFoundController.onPageLoad("XVM000").url
    }

    "redirect to no results found with the trimmed search term when nothing matches" in {
      val result = controller(clientsList, Some(emptyUserAnswers)).onPageLoad()(
        FakeRequest("GET", "/agent/client-list?search=%20nomatch%20")
      )

      status(result) mustBe SEE_OTHER
      redirectLocation(result).value mustBe
        controllers.agent.routes.NoResultsFoundController.onPageLoad("nomatch").url
    }

    "show an error with the full client list when the search is submitted blank" in
      Seq("", "%20%20").foreach { search =>
        val result = controller(clientsList, Some(emptyUserAnswers)).onPageLoad()(
          FakeRequest("GET", s"/agent/client-list?search=$search")
        )

        status(result) mustBe BAD_REQUEST
        val doc = org.jsoup.Jsoup.parse(contentAsString(result))
        doc.select(".govuk-error-summary").size mustBe 1
        doc.select("tbody").text must include("ABC Ltd")
        doc.select("tbody").text must include("XYZ Builders")
      }

    "not show an error on first visit" in {
      val result = controller(clientsList, Some(emptyUserAnswers)).onPageLoad()(FakeRequest())

      status(result) mustBe OK
      contentAsString(result) must not include "govuk-error-summary"
    }

    "search clients case insensitively" in {
      val result = controller(clientsList, Some(emptyUserAnswers)).onPageLoad()(
        FakeRequest("GET", "/agent/client-list?search=abc")
      )

      status(result) mustBe OK
      contentAsString(result) must include("ABC Ltd")
    }

    "when Query Parameter in URL begins with spaces then redirect to ClientListController with a trimmed Query Parameter" in {
      val result = controller(clientsList, Some(emptyUserAnswers)).onPageLoad()(
        FakeRequest("GET", "/agent/client-list?search=+++abc")
      )
      redirectLocation(result).value mustBe controllers.agent.routes.ClientListController
        .onPageLoad()
        .url + s"?search=abc"
    }

    "display all clients when the search is cleared" in {
      val result =
        controller(clientsList, Some(emptyUserAnswers)).onPageLoad()(FakeRequest("GET", "/agent/client-list"))

      status(result) mustBe OK

      val body = contentAsString(result)
      body must include("ABC Ltd")
      body must include("XYZ Builders")
      body must include("Betelgeuse Construction 3")
      body must include("Heritage Contractors 4")
    }

    "display the clear search link" in {
      val result = controller(clientsList, Some(emptyUserAnswers)).onPageLoad()(
        FakeRequest("GET", "/agent/client-list?search=ABC")
      )

      status(result) mustBe OK

      val body = contentAsString(result)
      body must include(controllers.agent.routes.ClientListController.onPageLoad().url)
    }

    "display a remove link for each client" in {
      val result =
        controller(clientsList, Some(emptyUserAnswers)).onPageLoad()(FakeRequest("GET", "/agent/client-list"))

      status(result) mustBe OK

      val body = contentAsString(result)
      body must include("Remove")
      body must include("ABC Ltd")
      body must include("XYZ Builders")
    }

    "preserve the search query when navigating between pages" in {
      val testClients = createClients(15).map(client => client.copy(clientName = Some("Smith Limited")))
      val result      = controller(testClients, Some(emptyUserAnswers)).onPageLoad()(
        FakeRequest("GET", "/agent/client-list?search=Smith")
      )

      status(result) mustBe OK

      val body = contentAsString(result)
      body must include("search=Smith")
      body must include("page=2")
    }

    "return to the first page when no page parameter is provided" in {
      val result =
        controller(createClients(15), Some(emptyUserAnswers)).onPageLoad()(
          FakeRequest("GET", "/agent/client-list")
        )

      status(result) mustBe OK

      val doc = org.jsoup.Jsoup.parse(contentAsString(result))
      doc.select("tbody tr").size mustBe 10
      doc.select("tbody").text must include("Test Client 01")
      doc.select("tbody").text must include("Test Client 11")
      doc.select("tbody").text must not include "Test Client 05"
    }

    "handle invalid page parameters by showing the first page" in {
      val result = controller(createClients(15), Some(emptyUserAnswers)).onPageLoad()(
        FakeRequest("GET", "/agent/client-list?page=invalid")
      )

      status(result) mustBe OK

      val doc = org.jsoup.Jsoup.parse(contentAsString(result))
      doc.select("tbody tr").size mustBe 10
      doc.select("tbody").text must include("Test Client 01")
      doc.select("tbody").text must include("Test Client 11")
      doc.select("tbody").text must not include "Test Client 05"
    }

    "redirects to system error when manage service fails" in {
      val failingService = new ManageService(null, null) {
        override def resolveAndStoreAgentClients(ua: UserAnswers)(using
          HeaderCarrier
        ): Future[(List[AgentClient], UserAnswers)] =
          Future.failed(new RuntimeException("Service unavailable"))
      }

      val controller = new ClientListController(
        mcc.messagesApi,
        new FakeAgentIdentifierAction(bodyParsers),
        clientListCheck,
        new FakeDataRetrievalAction(Some(emptyUserAnswers)),
        new DataRequiredActionImpl(),
        failingService,
        new ClientSearchFormProvider(),
        mcc,
        view
      )

      val result = controller.onPageLoad()(FakeRequest())

      status(result) mustBe SEE_OTHER
      redirectLocation(result).value mustBe
        controllers.routes.SystemErrorController.onPageLoad().url
    }

    "handle a page number greater than the total pages" in {
      val result = controller(createClients(15), Some(emptyUserAnswers)).onPageLoad()(
        FakeRequest("GET", "/agent/client-list?page=100")
      )

      status(result) mustBe OK

      val doc = org.jsoup.Jsoup.parse(contentAsString(result))
      doc.select("tbody tr").size mustBe 5
      doc.select("tbody").text must include("Test Client 05")
      doc.select("tbody").text must include("Test Client 09")
      doc.select("tbody").text must not include "Test Client 01"
      doc.select("tbody").text must not include "Test Client 15"
    }

    "shows client removed success banner when flash is present" in {
      val request = FakeRequest()
        .withFlash("clientSuccess" -> "clientRemoved")

      val result =
        controller(clientsList, Some(emptyUserAnswers)).onPageLoad()(request)

      status(result) mustBe OK

      val doc = org.jsoup.Jsoup.parse(contentAsString(result))

      doc.select(".govuk-notification-banner--success").size mustBe 1
      doc.text must include("Client removed")
    }

    "does not show success banner when flash is absent" in {
      val result =
        controller(clientsList, Some(emptyUserAnswers)).onPageLoad()(FakeRequest())

      status(result) mustBe OK

      val doc = org.jsoup.Jsoup.parse(contentAsString(result))

      doc.select(".govuk-notification-banner--success").size mustBe 0
    }

  }

  "downloadClientList" - {

    "must return a CSV file with all mock clients" in {

      val result = controller(clientsList, Some(emptyUserAnswers.set(AgentClientsPage, clientsList).success.value))
        .downloadClientList()(FakeRequest())

      status(result) mustBe OK
      contentType(result) mustBe Some("text/csv")
      header("Content-Disposition", result).value mustBe "attachment; filename=MgdAgentClientList.csv"

      val expectedBody = Seq(
        expectedHeader,
        "\"ABC Ltd\",\"XVM00000001001\",\"EZ00100\"",
        "\"XYZ Builders\",\"XAM00000001002\",\"CD002\"",
        "\"Betelgeuse Construction 3\",\"XCM00000001003\",\"UP374\"",
        "\"Heritage Contractors 4\",\"XEM00000001004\",\"WY080\""
      ).mkString("\n")

      contentAsString(result) mustBe expectedBody
    }

    "agent landing when no userAnswers" in {

      val result = controller(clientsList, None).downloadClientList()(FakeRequest())

      status(result) mustBe SEE_OTHER
      redirectLocation(result).value mustBe controllers.agent.routes.ManageYourDetailsController.onPageLoad().url
    }

    "must neutralise CSV injection for dangerous leading characters" in {
      val dangerousClients = List(
        AgentClient(
          regime = "MGD",
          regNumber = "RN1",
          clientName = Some("""=Company("x")"""),
          agentOwnRef = Some("=ABC")
        ),
        AgentClient(
          regime = "MGD",
          regNumber = "RN2",
          clientName = Some("\t=Company(\"x\")"),
          agentOwnRef = Some("\t=ABC2")
        ),
        AgentClient(
          regime = "MGD",
          regNumber = "RN3",
          clientName = Some("\r=Company(\"x\")"),
          agentOwnRef = Some("\r=ABC3")
        ),
        AgentClient(
          regime = "MGD",
          regNumber = "RN4",
          clientName = Some("\n=Company(\"x\")"),
          agentOwnRef = Some("\n=ABC4")
        )
      )

      val result =
        controller(dangerousClients, Some(emptyUserAnswers.set(AgentClientsPage, dangerousClients).success.value))
          .downloadClientList()(FakeRequest())
      status(result) mustBe OK

      val expectedBody = Seq(
        expectedHeader,
        "\"'=Company(\"\"x\"\")\",\"RN1\",\"'=ABC\"",
        "\"'\t=Company(\"\"x\"\")\",\"RN2\",\"'\t=ABC2\"",
        "\"'\r=Company(\"\"x\"\")\",\"RN3\",\"'\r=ABC3\"",
        "\"'\n=Company(\"\"x\"\")\",\"RN4\",\"'\n=ABC4\""
      ).mkString("\n")

      contentAsString(result) mustBe expectedBody
    }

    "redirects to manage your details when the list is Nil" in {
      val result = controller(Nil, Some(emptyUserAnswers)).downloadClientList()(FakeRequest())
      status(result) mustBe SEE_OTHER
      redirectLocation(result).value mustBe controllers.agent.routes.ManageYourDetailsController.onPageLoad().url
    }
  }

  private def expectedHeader =
    val bom  = "\uFEFF"
    val msgs = messages(app)
    bom + Seq(
      msgs("clientList.download.th.clientName"),
      msgs("clientList.download.th.regNumber"),
      msgs("clientList.download.th.clientReference")
    ).mkString(",")
}
