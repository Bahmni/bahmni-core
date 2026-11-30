# Reopen an EOC: how the backend works, line by line

A user holding `app:eoc:reopen` can reopen an episode of care (EOC) that is **Finalized, Submitted or
Cancelled**, giving a reason. The EOC moves to **Completed** (`AssessmentState.IN_PROGRESS`), which
unlocks it. Cancelled orders stay cancelled. The care manager is not touched by the reopen.

There is **no new endpoint**. Reopen is the ordinary program state change that finalise and cancel
already use. The reason travels in one extra key of that request, and is stored by bahmni-core.

Contents

1. [Who owns what](#1-who-owns-what)
2. [The request](#2-the-request)
3. [Full flow](#3-full-flow)
4. [bahmni-core, line by line](#4-bahmni-core-line-by-line)
5. [iom-extension, line by line](#5-iom-extension-line-by-line)
6. [Configuration](#6-configuration)
7. [How the action reaches the Actions dropdown](#7-how-the-action-reaches-the-actions-dropdown)
8. [Why a ThreadLocal](#8-why-a-threadlocal)
9. [Why `STATE_TRANSITION_REASON.remove()` and the two lines in `save`](#9-why-the-two-lines-in-save)
10. [Why the getter returns null](#10-why-the-getter-returns-null)
11. [Why not other ways](#11-why-not-other-ways)
12. [Decisions, risks, and what is not verified](#12-decisions-risks-and-what-is-not-verified)
13. [Deploy order](#13-deploy-order)

---

## 1. Who owns what

| Repository | Owns |
|---|---|
| `bahmni-core` | Storing the **reason** against the state transition: table, entity, mapping, DAO, the `stateTransitionReason` request key, the service overload. Generic: any program, any transition. |
| `openmrs-module-iom-extension` | The **rules**: who may reopen, from which states, what the program looks like afterwards, the episode. It holds no reason table and never reads the reason. |
| `iom-systemx-config` | Reason concepts and their set, the privilege, the Doctor role, the `reopen` action in `app.json`, labels. |
| `bahmni-apps-frontend` | The modal, which sends the reason as `stateTransitionReason` (never as `outcome`). |

## 2. The request

```
POST /openmrs/ws/rest/v1/bahmniprogramenrollment/{programUuid}
{
  "uuid": "<programUuid>",
  "states": [ { "state": { "uuid": "<Completed state uuid>" }, "startDate": "<program dateCompleted>" } ],
  "stateTransitionReason": "<reason concept uuid>"
}
```

Frontend: `updateProgramState(programUuid, stateUuid, undefined, dateCompleted, reason.uuid)` in
`packages/bahmni-services/src/programService/programService.ts`. The fifth argument becomes
`stateTransitionReason`; the third (`outcome`) stays `undefined` for a reopen.

`startDate` is the program's `dateCompleted` on purpose. `PatientProgram.transitionToState` gives the
new state `endDate = program.dateCompleted`; a new state that starts *after* that date would end before
it starts, which is the "End date can't be before start date" error seen earlier.

## 3. Full flow

```
Frontend            POST bahmniprogramenrollment/{uuid}   (body above)
   |
   v  OpenMRS REST: DelegatingCrudResource.update
          getByUniqueId(uuid)                       -> the PatientProgram
          setConvertedProperties(program, body)     -> for each key: getProperty, then setProperty
              "states"                -> core setStates -> program.transitionToState(Completed, startDate)
                                         (adds ONE new PatientState, no id yet)
              "stateTransitionReason" -> BahmniProgramEnrollmentResource.setStateTransitionReason
                                         (stores the Concept in a ThreadLocal)
          save(program)                             -> BahmniProgramEnrollmentResource.save
   |
   v  bahmni-core: BahmniProgramEnrollmentResource.save
          reason = ThreadLocal.get(); ThreadLocal.remove()
          BahmniProgramWorkflowService.savePatientProgram(program, reason)
   |
   v  bahmni-core: BahmniProgramWorkflowServiceImpl.savePatientProgram(program, reason)
          1. addedState = the state with no id yet               (before any query)
          2. preSaveValidation(program)  -----------------------> iom-extension ProgramSaveValidatorImpl
                                                                   -> handleReopened (privilege, open state,
                                                                      clear outcome + dateCompleted, episode)
          3. dateCompleted default (only if an outcome is set)
          4. super.savePatientProgram(program)                    (core: the state gets its id)
          5. PatientStateTransitionReasonDao.save(new PatientStateTransitionReason(addedState, reason))
          6. createEpisodeIfRequired(program)
```

Everything from step 1 to 6 runs in one transaction (`@Transactional` on the service method), so a
failure anywhere rolls back the program change **and** the reason row together.

---

## 4. bahmni-core, line by line

### 4.1 Table: `bahmnicore-omod/src/main/resources/liquibase.xml`

Changeset `bahmni-core-patient-state-transition-reason-20261130`.

| Part | What it does |
|---|---|
| `<preConditions onFail="MARK_RAN"><not><tableExists .../></not>` | Run only if the table is missing; if it exists, mark the changeset as run and skip it, so a re-run never fails. |
| `patient_state_transition_reason_id INT autoIncrement PK` | Primary key. |
| `patient_state_id INT NOT NULL` | The transition: the `patient_state` row that was created by it. |
| `reason_concept_id INT NOT NULL` | The reason, a concept. |
| `uuid CHAR(38) NOT NULL UNIQUE` | OpenMRS convention: every entity has a uuid. |
| `creator`, `date_created` (NOT NULL), `changed_by`, `date_changed` | Audit columns of `BaseOpenmrsData`. |
| `voided` (default false), `voided_by`, `date_voided`, `void_reason` | Soft-delete columns of `BaseOpenmrsData`. |
| FK `_state_fk` | `patient_state_id` -> `patient_state.patient_state_id`. |
| FK `_concept_fk` | `reason_concept_id` -> `concept.concept_id`. |
| FK `_creator_fk`, `_changed_by_fk`, `_voided_by_fk` | The three user columns -> `users.user_id`. |
| index `_state_idx` | Lookup by state. |

One row per transition that carried a reason. A program reopened three times has three
`patient_state` rows and three reason rows, each tied to its own state. Nothing is overwritten.

#### 4.1.1 Table structure (as created in MySQL)

```sql
CREATE TABLE `patient_state_transition_reason` (
  `patient_state_transition_reason_id` int          NOT NULL AUTO_INCREMENT,
  `patient_state_id`                   int          NOT NULL,   -- the transition
  `reason_concept_id`                  int          NOT NULL,   -- the reason
  `uuid`                               char(38)     NOT NULL,
  `creator`                            int          NOT NULL,
  `date_created`                       datetime     NOT NULL,
  `changed_by`                         int          DEFAULT NULL,
  `date_changed`                       datetime     DEFAULT NULL,
  `voided`                             tinyint(1)   NOT NULL DEFAULT '0',
  `voided_by`                          int          DEFAULT NULL,
  `date_voided`                        datetime     DEFAULT NULL,
  `void_reason`                        varchar(255) DEFAULT NULL,
  PRIMARY KEY (`patient_state_transition_reason_id`),
  UNIQUE KEY `uuid` (`uuid`),
  KEY `patient_state_transition_reason_state_idx` (`patient_state_id`),
  CONSTRAINT `patient_state_transition_reason_state_fk`      FOREIGN KEY (`patient_state_id`)  REFERENCES `patient_state` (`patient_state_id`),
  CONSTRAINT `patient_state_transition_reason_concept_fk`    FOREIGN KEY (`reason_concept_id`) REFERENCES `concept` (`concept_id`),
  CONSTRAINT `patient_state_transition_reason_creator_fk`    FOREIGN KEY (`creator`)           REFERENCES `users` (`user_id`),
  CONSTRAINT `patient_state_transition_reason_changed_by_fk` FOREIGN KEY (`changed_by`)        REFERENCES `users` (`user_id`),
  CONSTRAINT `patient_state_transition_reason_voided_by_fk`  FOREIGN KEY (`voided_by`)         REFERENCES `users` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
```

This is the output of `SHOW CREATE TABLE` on the local server, with the key columns annotated and the
duplicate secondary indexes MySQL adds for each foreign key left out.

| Column | Type | Null | Meaning |
|---|---|---|---|
| `patient_state_transition_reason_id` | int, auto-increment | no | Primary key. |
| `patient_state_id` | int | no | **Which transition.** FK to `patient_state`. |
| `reason_concept_id` | int | no | **Which reason.** FK to `concept`. |
| `uuid` | char(38), unique | no | OpenMRS identifier. |
| `creator`, `date_created` | int, datetime | no | Who saved it and when (filled by `AuditableInterceptor`). |
| `changed_by`, `date_changed` | int, datetime | yes | Set on edit. |
| `voided`, `voided_by`, `date_voided`, `void_reason` | tinyint, int, datetime, varchar | `voided` no, rest yes | Soft delete. |

#### 4.1.2 How it is referenced

```
                         +--------------------------------------+
                         |  patient_program                     |
                         |  patient_program_id  (PK)            |
                         +------------------+-------------------+
                                            | 1
                                            | has many
                                            | N
                         +------------------v-------------------+
                         |  patient_state                       |   one row per state change:
                         |  patient_state_id    (PK)            |   In Progress, Finalized,
                         |  patient_program_id  (FK)            |   Submitted, Cancelled, Completed...
                         |  state               (FK workflow)   |
                         |  start_date, end_date                |
                         +------------------+-------------------+
                                            | 1
                                            | has at most one reason
                                            | 0..1
        +-----------------------------------v------------------------------------+
        |  patient_state_transition_reason                                       |
        |  patient_state_transition_reason_id (PK)                               |
        |  patient_state_id   (FK) -----> patient_state.patient_state_id         |
        |  reason_concept_id  (FK) -----> concept.concept_id  --+                |
        |  creator / changed_by / voided_by (FK) -> users.user_id|               |
        +--------------------------------------------------------|---------------+
                                                                 |
                                            +--------------------v--------------+
                                            |  concept                          |
                                            |  one of the members of the        |
                                            |  "EOC Reopen Reasons" concept set |
                                            +-----------------------------------+
```

* The row points **down to the transition**, not up to the program. The program is reached through the
  state: `reason -> patient_state -> patient_program`.
* A state has **zero or one** reason row in practice. The schema does not enforce one-per-state: the
  index on `patient_state_id` is not unique, and the service writes one row per save that carries a
  reason.
* Only states created by a reopen get a row. All other states (finalise, submit, cancel) have none.
* In Hibernate (`PatientStateTransitionReason.hbm.xml`) the two links are `many-to-one`:
  `patientState` -> `org.openmrs.PatientState` and `reason` -> `org.openmrs.Concept`. There is no
  collection on `PatientState`, so core's class is untouched and the reverse direction is a query.

#### 4.1.3 Reading it

All reasons given for one program, oldest first:

```sql
SELECT ps.patient_state_id, ps.start_date,
       cn.name AS reason, r.creator, r.date_created
FROM patient_state_transition_reason r
JOIN patient_state ps ON ps.patient_state_id = r.patient_state_id
JOIN concept_name cn  ON cn.concept_id = r.reason_concept_id
                     AND cn.concept_name_type = 'FULLY_SPECIFIED' AND cn.locale = 'en'
WHERE ps.patient_program_id = :programId AND r.voided = 0
ORDER BY ps.start_date;
```

Sample from the local server (rows 1 to 5, before the reason concepts were replaced):

| id | patient_state_id | patient_program_id | reason_concept_id | reason |
|---|---|---|---|---|
| 1 | 56 | 10 | 59276 | Reopen reason 2 |
| 2 | 58 | 10 | 59275 | Reopen reason 1 |
| 3 | 61 | 10 | 59277 | Reopen reason 3 |
| 4 | 63 | 10 | 59275 | Reopen reason 1 |
| 5 | 66 | 11 | 59275 | Reopen reason 1 |

Program 10 was reopened four times and each reopen has its own row, so the history is kept.

**Constraints that matter when changing data:**
* A `patient_state` row that has a reason row **cannot be deleted** (`_state_fk`). Core cascades
  `all-delete-orphan` on a program's states, so purging a program's states would fail until its reason
  rows are removed first.
* A reason concept that is referenced **cannot be deleted** (`_concept_fk`). Retire the concept
  instead, as with the four placeholder concepts that these rows point at.
* The reason is a plain concept id. The table does not check it belongs to the reopen set; the server
  accepts any concept (section 12).

### 4.2 Entity: `model/PatientStateTransitionReason.java`

```java
public class PatientStateTransitionReason extends BaseOpenmrsData {
```
`BaseOpenmrsData` gives uuid, creator, dateCreated, changedBy, dateChanged, voided, voidedBy,
dateVoided, voidReason. These are the audit columns of the table.

```java
private Integer id;
private PatientState patientState;
private Concept reason;
```
`id` is the primary key. `patientState` is the transition. `reason` is the coded reason.

```java
public PatientStateTransitionReason() { super(); setVoided(false); }
```
No-argument constructor that Hibernate needs. `voided` is a NOT NULL column, so it starts as `false`.

```java
public PatientStateTransitionReason(PatientState patientState, Concept reason) {
    this(); this.patientState = patientState; this.reason = reason;
}
```
The constructor the service uses.

```java
@Override public Integer getId() { return id; }
@Override public void setId(Integer id) { this.id = id; }
```
`BaseOpenmrsData` implements `OpenmrsObject`, which requires `getId`/`setId`.

### 4.3 Mapping: `PatientStateTransitionReason.hbm.xml`

* `<class name="PatientStateTransitionReason" table="patient_state_transition_reason" batch-size="25">`
  links the class to the table.
* `<id name="id" ... column="patient_state_transition_reason_id" unsaved-value="0">` with
  `<generator class="native">`: the database generates the id (auto-increment on MySQL). `unsaved-value="0"`
  is the OpenMRS convention.
* `<property name="uuid" ... not-null="true" length="38" unique="true"/>`.
* `<many-to-one name="patientState" class="org.openmrs.PatientState" column="patient_state_id" not-null="true"/>`
  and `<many-to-one name="reason" class="org.openmrs.Concept" column="reason_concept_id" not-null="true"/>`:
  the two links. `not-null` makes Hibernate refuse to save a row without them.
* The remaining `<property>` and `<many-to-one>` lines map the audit and void columns one to one.

Registered in `bahmnicore-omod/src/main/resources/config.xml` by adding
`PatientStateTransitionReason.hbm.xml` to `<mappingFiles>`. Without that line Hibernate never loads it.

### 4.4 DAO

`PatientStateTransitionReasonDao.save(PatientStateTransitionReason)` is the interface.
`PatientStateTransitionReasonDaoImpl`:

```java
private SessionFactory sessionFactory;
public void setSessionFactory(SessionFactory sessionFactory) { this.sessionFactory = sessionFactory; }
```
Spring injects the factory through the setter (see the bean below).

```java
sessionFactory.getCurrentSession().saveOrUpdate(patientStateTransitionReason);
return patientStateTransitionReason;
```
Uses the session of the **current transaction**, so the insert joins the transaction opened by the
service method. `saveOrUpdate` inserts a new object and updates an existing one. Audit columns
(`creator`, `date_created`) are filled in by OpenMRS's `AuditableInterceptor` when a `BaseOpenmrsData`
is saved.

Bean, in `bahmnicore-api/src/main/resources/moduleApplicationContext.xml`:

```xml
<bean id="patientStateTransitionReasonDao" class="...PatientStateTransitionReasonDaoImpl">
    <property name="sessionFactory"><ref bean="sessionFactory"/></property>
</bean>
```

### 4.5 Service: `BahmniProgramWorkflowService` and `BahmniProgramWorkflowServiceImpl`

Interface:

```java
@Transactional
@Authorized({"Add Patient Programs", "Edit Patient Programs"})
PatientProgram savePatientProgram(PatientProgram patientProgram, Concept stateTransitionReason);
```
`@Transactional` opens the transaction that covers the program save and the reason row.
`@Authorized` mirrors the privileges core's own `savePatientProgram` requires.

Implementation:

```java
@Autowired(required = false)
private PatientStateTransitionReasonDao patientStateTransitionReasonDao;
```
Injected by Spring. `required = false` matches the other optional collaborators in this class; a null DAO
would only matter if a reason were actually passed.

```java
public PatientProgram savePatientProgram(PatientProgram patientProgram) throws APIException {
    return savePatientProgram(patientProgram, null);
}
```
The old one-argument method now delegates with no reason, so every existing caller behaves as before.

```java
public PatientProgram savePatientProgram(PatientProgram patientProgram, Concept stateTransitionReason) throws APIException {
    PatientState addedState = stateTransitionReason == null ? null : findStateBeingAdded(patientProgram);
```
Picks the state this save adds **first**, before the validators run. Why first: a validator that
queries the database makes Hibernate flush pending inserts, so the new state would already have an id
by the time the validators finish, and could no longer be told from the old states. No reason means no
state is needed, so the search is skipped.

```java
    preSaveValidation(patientProgram);
```
Runs every `BahmniProgramServiceValidator` bean; iom-extension's `ProgramSaveValidatorImpl` is one.

```java
    if (patientProgram.getOutcome() != null && patientProgram.getDateCompleted() == null) {
        patientProgram.setDateCompleted(new Date());
    }
```
Existing behaviour: a program with an outcome and no end date is closed now. For a reopen this does
nothing, because the validator has cleared the outcome.

```java
    PatientProgram bahmniPatientProgram = super.savePatientProgram(patientProgram);
```
Core's save. The `states` set cascades (`all-delete-orphan`), so the new state is inserted and gets its id.

```java
    if (addedState != null) {
        patientStateTransitionReasonDao.save(new PatientStateTransitionReason(addedState, stateTransitionReason));
    }
```
Only now, with the program saved, is the reason written, tied to the state the save created. Skipped when
there is no reason or no new state.

```java
    createEpisodeIfRequired(bahmniPatientProgram);
    return bahmniPatientProgram;
```
Existing behaviour.

```java
private PatientState findStateBeingAdded(PatientProgram patientProgram) {
    for (PatientState state : patientProgram.getStates()) {
        if (state.getPatientStateId() == null) { return state; }
    }
    return null;
}
```
A state with no id has never been saved, so it is the one this request added. Returns `null` when the
save adds nothing.

### 4.6 Resource: `BahmniProgramEnrollmentResource`

```java
private static final ThreadLocal<Concept> STATE_TRANSITION_REASON = new ThreadLocal<Concept>();
```
Holds the reason between the setter and `save`. See sections 8 and 9.

```java
@PropertySetter("stateTransitionReason")
public static void setStateTransitionReason(PatientProgram instance, Concept reason) {
    STATE_TRANSITION_REASON.set(reason);
}
```
The framework calls this when the body has the key `stateTransitionReason`. It has already converted the
posted uuid into a `Concept`. A setter is only given the program and the value, and a program has nowhere
to keep a reason, so the value goes into the `ThreadLocal`. `instance` is unused for that reason.

```java
@PropertyGetter("stateTransitionReason")
public static Concept getStateTransitionReason(PatientProgram instance) { return null; }
```
See section 10.

```java
delegatingResourceDescription.addProperty("stateTransitionReason");
```
In `getUpdatableProperties()`. The framework rejects any posted key not listed there with
`ConversionException("Some properties are not allowed to be set")`.

```java
public PatientProgram save(PatientProgram delegate) {
    Concept stateTransitionReason = STATE_TRANSITION_REASON.get();
    STATE_TRANSITION_REASON.remove();
    return Context.getService(BahmniProgramWorkflowService.class).savePatientProgram(delegate, stateTransitionReason);
}
```
`save` is where the framework hands over the finished program. It takes the reason out of the
`ThreadLocal`, clears it (section 9), and passes both to the service.

---

## 5. iom-extension, line by line

### 5.1 Privilege

`PrivilegeConstants.REOPEN_EOC = "app:eoc:reopen"`. The privilege itself is created from the config repo
(`privileges.csv`).

### 5.2 Offering the action: `BahmniProgramWorkflowStateFilterImpl`

The filter decides which states the UI may offer. The frontend only shows the reopen action if Completed
is in `allowedStates`.

```java
PatientState patientCurrentState = patientProgram.getCurrentState(workflow);
if (patientCurrentState == null) {
    return reopenStatesOfEndedProgram(patientProgram, workflow);
}
```
`getCurrentState` is `null` for a program whose last state has ended (Submitted and Cancelled end the
program). Before, the filter returned nothing then; now it asks `reopenStatesOfEndedProgram`.

```java
case FINALIZED:
    allowedStates.add(findProgramStateByUuid(workflow, AssessmentState.SUBMITTED.getUuid()));
    addReopenState(allowedStates, workflow, currentState);
    break;
```
A Finalized program is still open, so it has a current state. Submitted was already offered; reopen is added.

```java
private List<ProgramWorkflowState> reopenStatesOfEndedProgram(...) {
    List<ProgramWorkflowState> allowedStates = new ArrayList<>();
    List<PatientState> states = patientProgram.statesInWorkflow(workflow, false);
    if (states.isEmpty()) { log.info(...); return allowedStates; }
    PatientState lastState = states.get(states.size() - 1);
    addReopenState(allowedStates, workflow,
        AssessmentState.fromUuid(lastState.getState().getConcept().getUuid()));
    return allowedStates;
}
```
For an ended program, takes the latest non-voided state (`statesInWorkflow(workflow, false)` excludes
voided ones, in order) and checks it. No states means nothing to offer.

```java
private void addReopenState(List<ProgramWorkflowState> allowedStates, ProgramWorkflow workflow, AssessmentState fromState) {
    if (fromState == null || !fromState.locksEpisode() || !Context.hasPrivilege(PrivilegeConstants.REOPEN_EOC)) {
        return;
    }
    allowedStates.add(findProgramStateByUuid(workflow, AssessmentState.IN_PROGRESS.getUuid()));
}
```
Three guards, any one stops the offer: an unknown state; a state that does not lock the EOC
(`locksEpisode()` is true only for FINALIZED, SUBMITTED, CANCELLED); a user without the privilege.
Otherwise Completed (`IN_PROGRESS`) is offered.

### 5.3 The rules: `ProgramSaveValidatorImpl.validate`

```java
if (patientProgram.getId() == null) { return; }
```
A brand-new program is not validated.

```java
ProgramWorkflow workflow = patientProgram.getProgram().getAllWorkflows().iterator().next();
PatientState patientCurrentState = patientProgram.getCurrentState(workflow);
if (patientCurrentState == null) {
    patientCurrentState = newState(patientProgram, workflow);
    if (patientCurrentState == null) {
        patientCurrentState = lastState(patientProgram, workflow);
    }
}
```
Finds "the state this save is about". Order of preference: the open current state; else the state being
added (no id); else the latest state. A reopen of an ended program lands in the second branch, because
the Completed state was just added and the program had no open state.

```java
AssessmentState currentState = patientCurrentState == null ? null : stateOf(patientCurrentState);
boolean addingState = patientCurrentState != null && patientCurrentState.getPatientStateId() == null;
AssessmentState previousSavedState = latestSavedState(patientProgram, workflow);
```
`addingState` is true when the chosen state has no id. `previousSavedState` is the latest state that
**already existed**. Both are read **before** the episode lookup on the next lines, for the same
flush-gives-it-an-id reason as in 4.5.

```java
Episode episode = appContext.getEpisodeService().getEpisodeForPatientProgram(patientProgram);
```
This is the database query that can flush the new state and give it an id.

```java
case IN_PROGRESS:
    if (addingState) { handleReopened(patientProgram, patientCurrentState, previousSavedState, episode); }
    break;
```
Completed is the target and a state is being added: this is a reopen candidate.

`handleReopened`:

```java
if (previousState == null || !previousState.locksEpisode()) { return; }
```
Only a move **from** Finalized, Submitted or Cancelled is a reopen. The ordinary Service in progress to
Completed move is left alone.

```java
PrivilegeHelper.checkPrivilege(PrivilegeConstants.REOPEN_EOC);
```
The server-side check. It throws if the user lacks the privilege, which aborts the whole save. The filter
only hides the button; this is what actually stops a direct API call.

```java
completedState.setEndDate(null);
```
`transitionToState` gave the new state `endDate = program.dateCompleted`. A reopened Completed state must
stay open.

```java
patientProgram.setOutcome(null);
patientProgram.setDateCompleted(null);
```
The program is active again, so `dateCompleted` goes. `outcome` is cleared because for a Cancelled EOC
it holds the cancel reason and for a Submitted one the grading; re-finalising works them out again, and
`handleSubmitted` skips when `outcome != null`. Clearing it also means a client that still sends the
reason as `outcome` cannot leave it on the program.

```java
appContext.getEpisodeServiceExtension().reopenEpisode(episode);
```
`EpisodeServiceExtensionImpl.reopenEpisode`: if the episode is already `ACTIVE` with no end date, do
nothing (Finalized and Submitted never touch the episode). Otherwise set status `ACTIVE`, clear
`dateEnded`, save. This is what puts a **Cancelled** episode back.

The validator does not read, validate or store the reason.

### 5.4 What is not touched

`EocLockServiceImpl`: it locks by the latest program state, so Completed unlocks with no change.
`CareManagerServiceImpl`: unchanged; the re-finaliser becomes the care manager through the existing
path, and expiry is recomputed on re-finalise. Cancelled orders are not touched: nothing un-discontinues
them.

---

## 6. Configuration

| Where | What |
|---|---|
| `masterdata/configuration/concepts/eoc_reopen_reason_concepts.csv` | 4 placeholder reason concepts and the set `67d508b9-3ff3-46e5-8cdf-c79643978c2a`. |
| `privileges.csv`, `roles.csv` | `app:eoc:reopen`, given to Doctor. |
| `openmrs/apps/clinical/v2/app.json` | The `reopen` action: `stateConceptUuid` (Completed), `requiredPrivileges`, `metadata.reasonConceptSetUuid`. |
| `openmrs/i18n/clinical/locale_*.json` | The menu label. |

The frontend reads all of this; nothing is hardcoded there. In the backend the privilege name, the
allowed source states and the Completed target are constants.

---

## 7. How the action reaches the Actions dropdown

The dropdown is the result of **two independent inputs that must both agree**: what the backend says is
*allowed* for this user and program right now, and what the config says is an *action* worth showing.
Neither alone shows a menu item.

```
 BACKEND (decides what is possible)                    CONFIG (decides what is shown)
 ----------------------------------                    ------------------------------
 BahmniProgramWorkflowStateFilterImpl                  iom-systemx-config  app.json
   -> allowedStates                                       contextInformation.program.actions[]
 BahmniProgramEnrollmentResource                           { type:"reopen", label,
   -> JSON "allowedStates"                                   stateConceptUuid, requiredPrivileges,
            |                                                metadata.reasonConceptSetUuid }
            v                                                       |
 GET bahmniprogramenrollment?patient=..&v=custom:(...,allowedStates,...)
            |                                                       v
            v                                          clinicalConfig (loaded by the clinical app)
 utils.ts  -> view model allowedStates[]                            |
            |                                                       v
            +-------------------> ProgramDetails <------ config={{fields, actions}} (ConsultationPage)
                                       |
                                       v
                       findAvailableAction('reopen')  ->  MenuItem in the MenuButton
```

### 7.1 Step 1: the backend decides what is allowed (iom-extension)

`BahmniProgramWorkflowStateFilterImpl.filterAllowedStates(patientProgram)` returns the list of workflow
states the program may move to. It is a `@Primary` bean, so it replaces Bahmni's default filter. It
decides which EOCs get a Reopen: every Finalized, Submitted and Cancelled one, for a user with the
privilege. The next four subsections show where that comes from.

#### 7.1.1 The rule is one flag on the enum: `AssessmentState.java`

```java
SERVICE_IN_PROGRESS("aeb822da-d00d-490e-bd8c-3b86b713b2c3"),
IN_PROGRESS("f51dd9c2-5ea0-4233-875e-65ac7cc3ba76"),            // this is "Completed"
ON_HOLD("b71de392-edfb-4739-8e20-7f953bf43e8a"),
FINALIZED("162b1d76-65d6-4817-8c36-b3faef4dd23e", true),
SUBMITTED("2e2e9099-ed5d-48ff-9a79-bcc652ded7c6", true),
CANCELLED("ec388bba-3aa5-488e-901c-1c4fdea8fdda", true);
```

The second constructor argument is `locksEpisode`, read through `locksEpisode()`. It is `true` for
exactly Finalized, Submitted and Cancelled. The other states use the one-argument constructor, which
sets it to `false`. That flag **is** the list of reopenable states: the filter holds no list of its own,
it asks the enum. The same flag already decides which EOCs are locked (`EocLockServiceImpl`), so "can be
reopened" and "is locked" can never drift apart.

#### 7.1.2 The check: `addReopenState`

```java
private void addReopenState(List<ProgramWorkflowState> allowedStates,
                            ProgramWorkflow workflow, AssessmentState fromState) {
  if (fromState == null
      || !fromState.locksEpisode()
      || !Context.hasPrivilege(PrivilegeConstants.REOPEN_EOC)) {
    return;
  }
  allowedStates.add(findProgramStateByUuid(workflow, AssessmentState.IN_PROGRESS.getUuid()));
}
```

Completed is added unless one of three things stops it: the state is unknown (`fromState == null`), it
is not a locking state, or the user lacks `app:eoc:reopen`. Finalized, Submitted and Cancelled pass the
second test and everything else fails it.

#### 7.1.3 Two paths call it, because those states look different to OpenMRS

**Finalized is still open**, so the program has a current state and the normal path finds it:

```java
case FINALIZED:
  allowedStates.add(findProgramStateByUuid(workflow, AssessmentState.SUBMITTED.getUuid()));
  addReopenState(allowedStates, workflow, currentState);
  break;
```

**Submitted and Cancelled end the program.** Every state then has an end date, so
`patientProgram.getCurrentState(workflow)` returns `null`, and the filter takes the first branch instead:

```java
if (patientCurrentState == null) {
  return reopenStatesOfEndedProgram(patientProgram, workflow);
}
```

```java
private List<ProgramWorkflowState> reopenStatesOfEndedProgram(PatientProgram patientProgram,
                                                               ProgramWorkflow workflow) {
  List<ProgramWorkflowState> allowedStates = new ArrayList<>();
  List<PatientState> states = patientProgram.statesInWorkflow(workflow, false);
  if (states.isEmpty()) { log.info("Patient state is either not active or unknown"); return allowedStates; }
  PatientState lastState = states.get(states.size() - 1);
  addReopenState(allowedStates, workflow,
      AssessmentState.fromUuid(lastState.getState().getConcept().getUuid()));
  return allowedStates;
}
```

`statesInWorkflow(workflow, false)` is the non-voided states in order, so the last element is the latest
state, and that is the one checked. **Before this change this path returned an empty list**, which is
why an ended EOC had no actions at all.

#### 7.1.4 Where Reopen is not offered

| Latest state | Branch | Offered |
|---|---|---|
| `SERVICE_IN_PROGRESS` | `case SERVICE_IN_PROGRESS` | Cancelled only |
| `IN_PROGRESS` (Completed) | `case IN_PROGRESS` | Finalized, Cancelled |
| `ON_HOLD` | no case | nothing |
| `FINALIZED` | `case FINALIZED` + `addReopenState` | Submitted, **Completed (reopen)** |
| `SUBMITTED` (ended) | `reopenStatesOfEndedProgram` | **Completed (reopen)** |
| `CANCELLED` (ended) | `reopenStatesOfEndedProgram` | **Completed (reopen)** |

Because the **latest** state decides, a program that was Submitted and then reopened sits in Completed
and shows no Reopen. When it is finalised again, Reopen is back.

The filter only controls what is *shown*. The server re-checks on the POST: `handleReopened` requires
`previousState.locksEpisode()` and the privilege (section 5.3), so a direct API call from a
non-reopenable state, or by a user without the privilege, is still refused.

### 7.2 Step 2: bahmni-core puts it in the response

`BahmniProgramWorkflowServiceImpl.getAllowedStatesForProgram(program)` builds the full list of
non-retired states, then, if a `BahmniProgramWorkflowStateFilter` bean exists, replaces it with the
filter's result:

```java
if (programWorkflowStateFilter != null) {
    states = programWorkflowStateFilter.filterAllowedStates(program);
}
```

`BahmniProgramEnrollmentResource` exposes that as a property of the enrollment:

```java
@PropertyGetter("allowedStates")
public static List<ProgramWorkflowState> getAllowedStatesForProgram(PatientProgram program) {
    return Context.getService(BahmniProgramWorkflowService.class).getAllowedStatesForProgram(program);
}
```

and lists `allowedStates` in the default and full representations (`parentRep.addProperty("allowedStates")`).
This is a **getter that runs on every GET**, so the list is computed fresh, per user, each time the
program is read. That is why the action appears or disappears immediately after a state change or a role change.

### 7.3 Step 3: the frontend fetches it

`packages/bahmni-services/src/programService/constants.ts`:

```ts
PATIENT_PROGRAMS_URL = (patientUUID) =>
  `${OPENMRS_REST_V1}/bahmniprogramenrollment?patient=${patientUUID}&v=${PROGRAM_ENROLLMENT_CUSTOM_REP}`;
```

`PROGRAM_ENROLLMENT_CUSTOM_REP` is `custom:(uuid,episodeUuid,patient,program,display,dateEnrolled,
dateCompleted,location,voided,allowedStates,outcome,states:(...),auditInfo,attributes)`. The word
`allowedStates` in it is what asks the server for the list; leave it out and the menu never appears.
`dateCompleted` is in it too, and the reopen modal needs it as the new state's start date.

`packages/bahmni-widgets/src/programDetails/utils.ts` then flattens each backend state into the shape the
component uses:

```ts
allowedStates: enrollment.allowedStates.map((state) => ({
  uuid: state.uuid,                  // the workflow state uuid (what gets posted back)
  display: state.concept.display,
  conceptUuid: state.concept.uuid,   // the concept uuid (what the config matches on)
})),
```

### 7.4 Step 4: the config says which states are actions

`iom-systemx-config/openmrs/apps/clinical/v2/app.json`, under `contextInformation.program.actions`:

```json
{
  "type": "reopen",
  "label": "PROGRAM_ACTION_REOPEN_EOC",
  "stateConceptUuid": "f51dd9c2-5ea0-4233-875e-65ac7cc3ba76",
  "requiredPrivileges": ["app:eoc:reopen"],
  "metadata": { "reasonConceptSetUuid": "67d508b9-3ff3-46e5-8cdf-c79643978c2a" }
}
```

* `type` tells the frontend which modal to open. `"reopen"` opens the reopen modal, `"cancel"` the cancel one.
* `label` is a translation key, looked up with `t(...)`, which is why it is also in the locale files.
* `stateConceptUuid` links the action to a state: the Completed concept.
* `requiredPrivileges` is a second, **frontend-side** privilege check.
* `metadata.reasonConceptSetUuid` is the concept set the modal loads its reason options from.

`ConsultationPage.tsx` passes it to the widget:

```tsx
<ProgramDetails programUUID={programUUID}
  config={{ fields: ...program?.fields ?? [],
            actions: clinicalConfig.contextInformation?.program?.actions ?? [] }} />
```

The schema (`apps/clinical/src/providers/clinicalConfig/schema.json`) leaves `type` a free string, so a
new action type needs no schema change.

### 7.5 Step 5: `ProgramDetails.tsx` joins the two

```tsx
const actions = config?.actions ?? [];
const isActionState = (state) => actions.some((a) => a.stateConceptUuid === state.conceptUuid);
const transitionStates = data.allowedStates.filter((state) => !isActionState(state));
```
A state that some action points at is **removed from the plain list of transition buttons**, so Completed
is not shown twice (once as "Completed", once as "Reopen").

```tsx
const findAvailableAction = (type: string) =>
  actions.find((action) =>
    action.type === type &&
    data.allowedStates.some((state) => state.conceptUuid === action.stateConceptUuid) &&
    action.requiredPrivileges.every((privilege) => hasPrivilege(userPrivileges, privilege)));
```
An action is available only when **all three** hold: the config has one of that `type`; the backend's
`allowedStates` contains its `stateConceptUuid`; the logged-in user holds every `requiredPrivileges`.

```tsx
const reopenAction = findAvailableAction('reopen');
const reopenState = data.allowedStates.find((s) => s.conceptUuid === reopenAction?.stateConceptUuid);
```
`reopenState` is the backend state object, whose `uuid` is what the modal posts.

```tsx
{reopenAction && (
  <MenuItem id="patient-programs-reopen-action" label={t(reopenAction.label)}
            onClick={() => setIsReopenModalOpen(true)} />
)}
```
Inside the `MenuButton` labelled with `PROGRAM_ACTIONS_BUTTON`: this is the dropdown entry. A divider is
drawn before Cancel when anything precedes it.

```tsx
const enableButtons = data.allowedStates && data.allowedStates.length > 0 &&
  hasEditPatientProgramsPrivilege &&
  (transitionStates.length > 0 || !!cancelAction || !!reopenAction);
```
The whole dropdown shows only if the user has `Edit Patient Programs`, and there is something to put in it.
`|| !!reopenAction` matters: on a locked EOC reopen is the **only** item, and without it the button would
not appear.

```tsx
{isReopenModalOpen && reopenAction && reopenState && (
  <ReopenEpisodeOfCareModal programUuid stateUuid={reopenState.uuid}
     dateCompleted={data.dateCompleted} action={reopenAction} ... />
)}
```
Clicking the item opens the modal, which loads the reasons from `action.metadata.reasonConceptSetUuid`
and, on submit, calls `updateProgramState(programUuid, stateUuid, undefined, dateCompleted, reason.uuid)`,
which is the request in section 2.

### 7.6 So when does "Reopen" appear?

| # | Condition | Where it is enforced |
|---|---|---|
| 1 | Program is Finalized, or ended in Submitted/Cancelled | backend filter |
| 2 | User has `app:eoc:reopen` | backend filter (`Context.hasPrivilege`) **and** frontend (`requiredPrivileges`) |
| 3 | User has `Edit Patient Programs` | frontend (`enableButtons`) |
| 4 | Config has an action `type: "reopen"` whose `stateConceptUuid` matches a state in `allowedStates` | frontend (`findAvailableAction`) |

Any one missing and the item is absent. Hiding the item is **not security**: the real check is
`PrivilegeHelper.checkPrivilege` in `handleReopened` (5.3), which stops a direct API call.

A product that wants a different reopen needs only config changes for the menu: another label, state,
privilege or reason set in `app.json`. The backend still decides the allowed source states and the
Completed target (section 6).

---

## 8. Why a ThreadLocal

**The gap.** The REST framework applies a posted property by calling a setter as
`setter(PatientProgram, value)`. Only later does it call `save(PatientProgram)`. A `PatientProgram` has no
field for a reason, so by the time `save` runs, the reason would be gone. But `save` is the only place
that can pass it to the service together with the finished program. Something has to hold the reason
between the two calls.

**Why not something else:**

| Holder | Problem |
|---|---|
| Instance field on the resource | The resource is a singleton shared by every request. Two requests at once would swap reasons. |
| Plain `static` field | The same, and the setters are `static` anyway. |
| Field on `PatientProgram` | Core's class and mapping; a module cannot add a column to it. And one program-level value would be overwritten by each reopen, losing history. |
| Program attribute | Belongs to the program, not to one transition; needs an attribute type configured; ties it to reopen only. |
| Posted state object | Core's `setStates` reads only `getState()` and `getStartDate()` and calls `transitionToState`, which builds a **new** `PatientState`. The posted object is thrown away. |
| `ThreadLocal` | One value **per thread**. A thread serves one request at a time, so the value is private to that request. Needs no new API, no change to core, no copied framework code. |

It relies on the framework running the setters and `save` on the same thread, which is how the servlet
request is processed.

## 9. Why the two lines in `save`

```java
Concept stateTransitionReason = STATE_TRANSITION_REASON.get();
STATE_TRANSITION_REASON.remove();
```

* **`get()`** reads what the setter stored for **this** request. If the body had no
  `stateTransitionReason`, the setter never ran and `get()` returns `null`, so ordinary program saves
  (finalise, cancel, enrol) pass `null` and behave exactly as before.
* **`remove()`** is needed because server threads are **pooled and reused**. If the value stayed, the
  next request on that thread, for a different program, would `get()` the old reason and record it
  against a transition that never had one.
* **Order matters.** `remove()` empties the slot, so the value is copied into a local first.
* **`remove()`, not `set(null)`.** `set(null)` leaves an empty entry in the thread's map, which can leak
  in a long-lived pool. `remove()` deletes the entry.

**Known gap:** if a request fails *after* the setter but *before* `save`, neither line runs and the
reason stays on that thread until some later request reaches `save`. Wrapping the update in
`try/finally` would close it; it is not done yet.

## 10. Why the getter returns null

```java
@PropertyGetter("stateTransitionReason")
public static Concept getStateTransitionReason(PatientProgram instance) { return null; }
```

Before it calls a setter, the framework reads the property's **current value** (`getProperty`) so it can
skip the setter when the posted value is unchanged. It looks for a registered `@PropertyGetter`, then a
bean getter on `PatientProgram`, and if neither exists it throws
`ConversionException("Could not get ... on PatientProgram")`. `PatientProgram` has no such property, so
**without this getter every reopen would fail**. `null` is correct because there is nothing stored, and
`null` never equals a posted concept, so the setter always runs.

## 11. Why not other ways

* **`update` override** that removes the key from the body, calls `super.update`, then finds the new
  state and writes the row: no shared state, but the row is written in a second step after the program
  save, and the new state is found by comparing ids before and after. Tried, then reverted at the user's request.
* **Reason inside each posted state** (`states[].stateTransitionReason`): the natural fit, but core's
  state resource rejects the key and core's `setStates` discards the posted object. It would need a
  Bahmni `states` setter copying core's logic, and still a holder to carry the reason to the save.
* **Storing the reason as `outcome`**: what the first version did. For Submitted, `outcome` holds the
  grading, and the UI showed the reason as the outcome. Never do this.

## 12. Decisions, risks, and what is not verified

Decisions: no new endpoint; a new table owned by bahmni-core, keyed to the state transition; the reason
is a concept; the reason is never `outcome`; requiring a reason is done in the frontend, so the server
does **not** validate it against the reasons set (a direct API call can store any concept, or none).

Risks: the stale-thread gap in section 9; the reason row is written for any program, any transition, if a
client sends the key.

**Verified:** iom-extension unit tests (validator, filter, lock, episode: 95 pass); frontend tests
(widgets 68, services 34).

**Not verified:**
* bahmni-core has **not been compiled or run**: the offline build cannot resolve its plugins. The new
  service tests and resource tests are unrun.
* That the framework calls the setter and `save` on the same thread.
* That the new state has its id when `super.savePatientProgram` returns (needed for `not-null`
  `patient_state_id`). This relies on the state insert happening during the core save.
* What the REST converter does for an unknown reason uuid.
* The Liquibase changeset against a real database.
* End to end: no reopen has been run against this design.

## 13. Deploy order

1. **bahmni-core** (new table, new key).
2. **iom-extension**.
3. **Frontend and config.**

The frontend sends `stateTransitionReason`; an older bahmni-core rejects it with "Some properties are
not allowed to be set". The frontend and iom-extension changes must ship together: iom-extension stops
reading `outcome`, so the old frontend's reopen would send the reason there, and it would be cleared
without being stored.
