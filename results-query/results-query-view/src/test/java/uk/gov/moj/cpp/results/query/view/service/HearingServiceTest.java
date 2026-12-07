package uk.gov.moj.cpp.results.query.view.service;

import static java.util.Arrays.asList;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.core.Is.is;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static uk.gov.justice.services.test.utils.core.random.RandomGenerator.PAST_LOCAL_DATE;
import static uk.gov.moj.cpp.results.query.view.TestTemplates.templateDefendant;
import static uk.gov.moj.cpp.results.query.view.TestTemplates.templateHearingResultDocument;
import static uk.gov.moj.cpp.results.query.view.TestTemplates.templateHearingResultDocuments;
import static uk.gov.moj.cpp.results.query.view.TestTemplates.templateHearingResultsAdded;
import static uk.gov.moj.cpp.results.query.view.TestTemplates.templateProsecutionCase;

import uk.gov.justice.core.courts.Defendant;
import uk.gov.justice.core.courts.Hearing;
import uk.gov.justice.core.courts.HearingResultsAdded;
import uk.gov.justice.core.courts.JurisdictionType;
import uk.gov.justice.core.courts.ProsecutionCase;
import uk.gov.justice.services.common.converter.JsonObjectToObjectConverter;
import uk.gov.justice.services.common.converter.ObjectToJsonObjectConverter;
import uk.gov.justice.services.common.converter.StringToJsonObjectConverter;
import uk.gov.moj.cpp.domains.results.shareresults.PublicHearingResulted;
import uk.gov.moj.cpp.results.persist.HearingResultedDocumentRepository;
import uk.gov.moj.cpp.results.persist.entity.HearingResultedDocument;
import uk.gov.moj.cpp.results.persist.entity.HearingResultedDocumentKey;
import uk.gov.moj.cpp.results.query.view.response.DefendantView;
import uk.gov.moj.cpp.results.query.view.response.HearingResultSummariesView;
import uk.gov.moj.cpp.results.query.view.response.HearingResultSummaryView;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import javax.json.JsonObject;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
public class HearingServiceTest {

    private static final LocalDate FROM_DATE = PAST_LOCAL_DATE.next();
    private static final String[] HEARING_TYPES = {"PTPH", "SENTENCE", "TRIAL"};
    private static final String HEARING_TYPE =
            HEARING_TYPES[new Random().nextInt(HEARING_TYPES.length)];

    @InjectMocks
    private HearingService hearingService;

    @Mock
    private ObjectToJsonObjectConverter objectToJsonObjectConverter;

    @Mock
    private JsonObjectToObjectConverter jsonObjectToObjectConverter;

    @Mock
    private StringToJsonObjectConverter stringToJsonObjectConverter;

    @Mock
    private HearingResultedDocumentRepository hearingResultedDocumentRepository;

    @Test
    public void shouldSearchAndFilterHearingByDefendantId() {
        final UUID hearingId = UUID.randomUUID();
        final HearingResultedDocument hearingResultedDocument = templateHearingResultDocument();
        PublicHearingResulted publicHearingResulted = uk.gov.moj.cpp.results.test.TestTemplates.basicShareResultsV2Template(JurisdictionType.MAGISTRATES);
        final UUID defendantId = publicHearingResulted.getHearing().getProsecutionCases().get(0).getDefendants().get(0).getId();
        HearingResultsAdded payload = new HearingResultsAdded(publicHearingResulted.getHearing(), publicHearingResulted.getSharedTime());
        List<ProsecutionCase> prosecutionCases = asList(templateProsecutionCase(), templateProsecutionCase(), templateProsecutionCase());
        payload = HearingResultsAdded.hearingResultsAdded().withValuesFrom(payload)
                .withHearing(Hearing.hearing().withValuesFrom(payload.getHearing())
                .withProsecutionCases(prosecutionCases)
                .build()).build();

        List<ProsecutionCase> finalProsecutionCases = new ArrayList<>();
        for (ProsecutionCase prosecutionCase : prosecutionCases) {
            finalProsecutionCases.add(ProsecutionCase.prosecutionCase().withValuesFrom(prosecutionCase)
                    .withDefendants(asList(templateDefendant(), templateDefendant(), templateDefendant()))
                    .build());

        }

        ProsecutionCase targetCase = finalProsecutionCases.get(1);
        Defendant targetDefendant = targetCase.getDefendants().get(1);
        targetDefendant = Defendant.defendant().withValuesFrom(targetDefendant)
                .withId(defendantId).build();
        targetCase.getDefendants().set(1, targetDefendant);
        payload.getHearing().getProsecutionCases().set(1, targetCase);

        JsonObject payloadJson = Mockito.mock(JsonObject.class);
        when(stringToJsonObjectConverter.convert(hearingResultedDocument.getPayload())).thenReturn(payloadJson);
        when(jsonObjectToObjectConverter.convert(payloadJson, HearingResultsAdded.class)).thenReturn(payload);
        when (hearingResultedDocumentRepository.findByHearingIdAndLatestHearingDay(hearingId)).thenReturn(hearingResultedDocument);

        //The test call !!!!!!!
        HearingResultsAdded result = hearingService.findHearingDetailsByHearingIdDefendantId(hearingId, defendantId);

        assertThat(result.getHearing().getProsecutionCases().size(), is(1));
        ProsecutionCase resultCase = result.getHearing().getProsecutionCases().get(0);
        assertThat(resultCase.getDefendants().size(), is(1));
        assertThat(resultCase.getId(), is(targetCase.getId()));
        Defendant resultDefendant = resultCase.getDefendants().get(0);
        assertThat(resultDefendant.getId(), is(targetDefendant.getId()));
    }

    @Test
    public void shouldSearchAndFilterHearingByHearingIdAndHearingDate() {
        final HearingResultedDocument hearingResultedDocument = templateHearingResultDocument();
        PublicHearingResulted publicHearingResulted = uk.gov.moj.cpp.results.test.TestTemplates.basicShareResultsV2Template(JurisdictionType.MAGISTRATES);
        HearingResultsAdded payload = new HearingResultsAdded(publicHearingResulted.getHearing(), publicHearingResulted.getSharedTime());

        final UUID hearingId = publicHearingResulted.getHearing().getId();
        final LocalDate hearingDate = publicHearingResulted.getHearingDay().get();

        JsonObject payloadJson = Mockito.mock(JsonObject.class);

        when(stringToJsonObjectConverter.convert(hearingResultedDocument.getPayload())).thenReturn(payloadJson);
        when(jsonObjectToObjectConverter.convert(payloadJson, HearingResultsAdded.class)).thenReturn(payload);
        when (hearingResultedDocumentRepository.findByHearingIdAndHearingDay(hearingId, hearingDate)).thenReturn(hearingResultedDocument);

        HearingResultsAdded result = hearingService.findHearingForHearingIdAndHearingDate(hearingId, hearingDate);

        assertThat(result.getHearing().getId(), is(hearingId));
    }

    @Test
    public void shouldSearchAndFilterHearingByHearingId() {
        final HearingResultedDocument hearingResultedDocument = templateHearingResultDocument();
        PublicHearingResulted publicHearingResulted = uk.gov.moj.cpp.results.test.TestTemplates.basicShareResultsV2Template(JurisdictionType.MAGISTRATES);
        HearingResultsAdded payload = new HearingResultsAdded(publicHearingResulted.getHearing(), publicHearingResulted.getSharedTime());

        final UUID hearingId = publicHearingResulted.getHearing().getId();

        JsonObject payloadJson = Mockito.mock(JsonObject.class);

        when(stringToJsonObjectConverter.convert(hearingResultedDocument.getPayload())).thenReturn(payloadJson);
        when(jsonObjectToObjectConverter.convert(payloadJson, HearingResultsAdded.class)).thenReturn(payload);
        when (hearingResultedDocumentRepository.findByHearingIdAndLatestHearingDay(hearingId)).thenReturn(hearingResultedDocument);

        HearingResultsAdded result = hearingService.findHearingForHearingId(hearingId);

        assertThat(result.getHearing().getId(), is(hearingId));
    }

    @Test
    public void shouldFindTheHearingsForHearingIdsInOneQueryInTheOrderOfTheIdsLeavingOutHearingsWithNoResults() {
        final UUID hearingId1 = UUID.randomUUID();
        final UUID hearingId2 = UUID.randomUUID();
        final UUID hearingIdWithNoResults = UUID.randomUUID();
        final HearingResultsAdded hearing1 = templateHearingResultsAdded();
        final HearingResultsAdded hearing2 = templateHearingResultsAdded();
        final HearingResultedDocument document1 = document(hearingId1, hearing1);
        final HearingResultedDocument document2 = document(hearingId2, hearing2);
        // The database returns the documents in any order
        when(hearingResultedDocumentRepository.findByHearingIdsAndLatestHearingDay(asList(hearingId1, hearingIdWithNoResults, hearingId2)))
                .thenReturn(asList(document2, document1));

        final List<HearingResultsAdded> hearings = hearingService.findHearingsForHearingIds(asList(hearingId1, hearingIdWithNoResults, hearingId2));

        assertThat(hearings, is(asList(hearing1, hearing2)));
    }

    @Test
    public void shouldFindNoHearingsWithoutQueryingWhenThereAreNoHearingIds() {
        assertThat(hearingService.findHearingsForHearingIds(new ArrayList<>()), is(new ArrayList<>()));
        verifyNoInteractions(hearingResultedDocumentRepository);
    }

    private HearingResultedDocument document(final UUID hearingId, final HearingResultsAdded hearingResultsAdded) {
        final HearingResultedDocument document = templateHearingResultDocument();
        document.setId(new HearingResultedDocumentKey(hearingId, LocalDate.now()));
        final JsonObject payloadJson = Mockito.mock(JsonObject.class);
        when(stringToJsonObjectConverter.convert(document.getPayload())).thenReturn(payloadJson);
        when(jsonObjectToObjectConverter.convert(payloadJson, HearingResultsAdded.class)).thenReturn(hearingResultsAdded);
        return document;
    }

    @Test
    public void shouldFindHearingResultSummariesFromDate() throws Exception {
        final List<HearingResultedDocument> hearingResultedDocuments = templateHearingResultDocuments(2);
        final List<HearingResultsAdded> payloadObjects = new ArrayList<>();
        for (HearingResultedDocument document : hearingResultedDocuments) {
            final HearingResultsAdded payloadObject = templateHearingResultsAdded();
            payloadObjects.add(payloadObject);
            final JsonObject payloadJsonObject = Mockito.mock(JsonObject.class);
            when(stringToJsonObjectConverter.convert(document.getPayload())).thenReturn(payloadJsonObject);
            when(jsonObjectToObjectConverter.convert(payloadJsonObject, HearingResultsAdded.class)).thenReturn(payloadObject);
        }

        when(hearingResultedDocumentRepository.findByFromDate(FROM_DATE)).thenReturn(hearingResultedDocuments);

        final HearingResultSummariesView hearingSummaries = hearingService.findHearingResultSummariesFromDate(FROM_DATE);
        assertThat(hearingSummaries.getResults().size(), is(2));

        checkSummary(hearingSummaries.getResults().get(0), payloadObjects.get(0));

    }

    private void checkSummary(final HearingResultSummaryView summary, final HearingResultsAdded hearingResultsAdded) {
        Hearing hearing0 = hearingResultsAdded.getHearing();
        ProsecutionCase prosecutionCase0 = hearing0.getProsecutionCases().get(0);

        assertThat(summary.getHearingId(), is(hearing0.getId()));
        assertThat(summary.getHearingDate(), is(hearing0.getHearingDays().get(0).getSittingDay().toLocalDate()));
        assertThat(summary.getHearingType(), is(hearing0.getType().getDescription()));
        assertThat(summary.getUrns(), is(asList(prosecutionCase0.getProsecutionCaseIdentifier().getCaseURN())));

        Defendant defendant = prosecutionCase0.getDefendants().get(0);
        DefendantView defendantSummary = summary.getDefendant();

        assertThat(defendantSummary.getFirstName(), is(defendant.getPersonDefendant().getPersonDetails().getFirstName()));
        assertThat(defendantSummary.getLastName(), is(defendant.getPersonDefendant().getPersonDetails().getLastName()));
        assertThat(defendantSummary.getPersonId(), is(defendant.getId()));
    }
}