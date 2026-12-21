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

package views.agent

import base.SpecBase
import forms.agent.ClientSearchFormProvider
import org.jsoup.Jsoup
import play.api.i18n.{Messages, MessagesApi}
import play.api.mvc.Request
import play.api.test.FakeRequest
import viewmodels.agent.ClientListViewModel
import views.html.agent.*
import models.PaginationParams

class AgentViewsSpec extends SpecBase {

  private val app                          = applicationBuilder().build()
  private implicit val request: Request[?] = FakeRequest()
  private implicit val messages: Messages  = app.injector.instanceOf[MessagesApi].preferred(request)

  "RetrievingClientView" - {
    "renders the retrieving heading" in {
      val doc = Jsoup.parse(app.injector.instanceOf[RetrievingClientView].apply().body)
      doc.title             must include(messages("retrievingClient.title"))
      doc.select("h1").text must include(messages("retrievingClient.heading"))
    }
  }

  "FailedToRetrieveClientView" - {
    "renders the failure heading and paragraph" in {
      val doc = Jsoup.parse(app.injector.instanceOf[FailedToRetrieveClientView].apply().body)
      doc.select("h1").text must include(messages("failedToRetrieveClient.heading"))
      doc.select("p").text  must include(messages("failedToRetrieveClient.p1"))
    }
  }

  "AgentLostAccessView" - {
    "renders the lost-access heading" in {
      val doc = Jsoup.parse(app.injector.instanceOf[AgentLostAccessView].apply().body)
      doc.select("h1").text must include(messages("agentLostAccess.heading"))
    }
  }

  "AgentLandingView" - {
    "renders the client name, reg number and the registration-certificate link" in {
      val view = app.injector.instanceOf[AgentLandingView]
      val doc  = Jsoup.parse(view("Acme Casinos", "XMM00000000123").body)

      doc.select("h1").text                    must include("Acme Casinos")
      doc.text                                 must include("XMM00000000123")
      doc.select("a").attr("href")             must not be empty
      doc.select("a").eachAttr("href").toArray must contain(
        controllers.routes.ViewRegistrationCertificateController.onPageLoad().url
      )
    }
  }

  "ClientListView" - {
    val view = app.injector.instanceOf[ClientListView]
    val form = new ClientSearchFormProvider()()

    "renders a row with a select link per client" in {
      val clients    = Seq(
        ClientListViewModel("Acme Casinos", "RN1", "ref1", "remove1"),
        ClientListViewModel("Bingo Ltd", "RN2", "ref2", "remove2")
      )
      val pagination = PaginationParams(clients.size, 10, 1)
      val doc        = Jsoup.parse(view(form.fill(""), clients, pagination).body)

      doc.select("tbody tr").size mustBe 2
      doc.text                                 must include("Acme Casinos")
      doc.select("a").eachAttr("href").toArray must contain(
        controllers.agent.routes.AgentLandingController.onPageLoad("RN1").url
      )
    }

    "renders the back link to the manage your details page" in {
      val pagination = PaginationParams(0, 10, 1)
      val doc        = Jsoup.parse(view(form.fill(""), Seq.empty, pagination).body)

      val backLink = doc.select("a.govuk-back-link")
      backLink.size mustBe 1
      backLink.attr("href") mustBe controllers.agent.routes.ManageYourDetailsController.onPageLoad().url
      backLink.text mustBe "Back"
    }

    "renders the blank search error when the form has errors" in {
      val pagination = PaginationParams(0, 10, 1)
      val doc        = Jsoup.parse(view(form.bind(Map("search" -> "")), Seq.empty, pagination).body)

      doc.title                               must startWith(messages("error.title.prefix"))
      doc.select(".govuk-error-summary a").attr("href") mustBe "#search"
      doc.select(".govuk-error-summary").text must include(messages("clientList.search.error.required"))
      doc.select("#search-error").text        must include(messages("clientList.search.error.required"))
      doc.select(".govuk-form-group--error").size mustBe 1
      doc.select("#search").hasClass("govuk-input--error") mustBe true
      doc.select("#search").attr("aria-describedby") mustBe "search-hint search-error"
    }

    "does not render the error by default" in {
      val pagination = PaginationParams(0, 10, 1)
      val doc        = Jsoup.parse(view(form.fill(""), Seq.empty, pagination).body)

      doc.select(".govuk-error-summary").size mustBe 0
      doc.select("#search-error").size mustBe 0
      doc.select("#search").attr("aria-describedby") mustBe "search-hint"
    }

    "renders the no-results message when the list is empty" in {
      val pagination = PaginationParams(0, 10, 1)
      val doc        = Jsoup.parse(view(form.fill("abc"), Seq.empty, pagination).body)

      doc.text must include(messages("clientList.noResults"))
    }

    "renders pagination when more than 10 clients exist" in {
      val clients    = Seq(ClientListViewModel("Acme Casinos", "RN1", "ref1", "remove1"))
      val pagination = PaginationParams(15, 10, 1)
      val doc        = Jsoup.parse(view(form.fill(""), clients, pagination).body)

      doc.select(".govuk-pagination").size mustBe 1
      doc.select(".govuk-pagination__next a").attr("href") mustBe
        controllers.agent.routes.ClientListController.onPageLoad().url + "?page=2"
    }

    "renders the remove link for each client" in {
      val clients    = Seq(
        ClientListViewModel("Acme Casinos", "RN1", "ref1", "remove1"),
        ClientListViewModel("Bingo Ltd", "RN2", "ref2", "remove2")
      )
      val pagination = PaginationParams(clients.size, 10, 1)
      val doc        = Jsoup.parse(view(form.fill(""), clients, pagination).body)

      doc.select("a[href='remove1']").size mustBe 1
      doc.select("a[href='remove2']").size mustBe 1
    }

    "renders previous and next links on the middle page" in {
      val clients    = Seq(ClientListViewModel("Acme Casinos", "RN1", "ref1", "remove1"))
      val pagination = PaginationParams(30, 10, 2)
      val doc        = Jsoup.parse(view(form.fill(""), clients, pagination).body)

      doc.select(".govuk-pagination__prev a").attr("href") mustBe
        controllers.agent.routes.ClientListController.onPageLoad().url + "?page=1"

      doc.select(".govuk-pagination__next a").attr("href") mustBe
        controllers.agent.routes.ClientListController.onPageLoad().url + "?page=3"

      doc.select(".govuk-pagination__item--current a").text mustBe "2"
    }

    "renders previous link but no next link on the last page" in {
      val clients    = Seq(ClientListViewModel("Bingo Ltd", "RN2", "ref2", "remove2"))
      val pagination = PaginationParams(25, 10, 3)
      val doc        = Jsoup.parse(view(form.fill(""), clients, pagination).body)

      doc.select(".govuk-pagination__prev").size mustBe 1
      doc.select(".govuk-pagination__next").size mustBe 0
    }

    "preserves and encodes search query in pagination links" in {
      val clients     = Seq(ClientListViewModel("Smith Limited", "RN1", "ref1", "remove1"))
      val pagination  = PaginationParams(25, 10, 1)
      val doc         = Jsoup.parse(view(form.fill("Smith Limited"), clients, pagination).body)
      val nextPageUrl = controllers.agent.routes.ClientListController.onPageLoad().url + "?page=2&search=Smith+Limited"

      doc.select(".govuk-pagination__next a").attr("href") mustBe nextPageUrl
    }

    "preserves and trims search query" in {
      val clients     = Seq(ClientListViewModel("Smith Limited", "RN1", "ref1", "remove1"))
      val pagination  = PaginationParams(25, 10, 1)
      val doc         = Jsoup.parse(view(form.fill("   AB"), clients, pagination).body)
      val nextPageUrl = controllers.agent.routes.ClientListController.onPageLoad().url + "?page=2&search=AB"

      doc.select(".govuk-pagination__next a").attr("href") mustBe nextPageUrl
    }

    "does not display record count when there are 10 or fewer clients" in {
      val clients = Seq(
        ClientListViewModel("Acme Casinos", "RN1", "ref1", "remove1"),
        ClientListViewModel("Bingo Ltd", "RN2", "ref2", "remove2")
      )

      val pagination = PaginationParams(clients.size, 10, 1)
      val doc        = Jsoup.parse(view(form.fill(""), clients, pagination).body)

      doc.text must not include "Displaying 1 to 2 of 2 records"
      doc.select(".govuk-pagination").size mustBe 0
    }

    "displays Not provided when client reference is empty" in {
      val clients = Seq(
        ClientListViewModel("Acme Casinos", "RN1", "", "remove1")
      )

      val pagination = PaginationParams(clients.size, 10, 1)
      val doc        = Jsoup.parse(view(form.fill(""), clients, pagination).body)

      doc.select("tbody tr td").get(2).text mustBe
        messages("clientList.clientReference.empty")
    }

  }

  "SecurityCheckView" - {
    "renders the checking-authorisation heading" in {
      val doc = Jsoup.parse(app.injector.instanceOf[views.html.SecurityCheckView].apply().body)
      doc.select("h1").text must include(messages("securityCheck.heading"))
    }
  }
}
