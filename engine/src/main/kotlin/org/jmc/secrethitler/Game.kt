package org.jmc.secrethitler

import java.security.SecureRandom
import kotlin.random.Random
import kotlin.random.asKotlinRandom

enum class Role { LIBERAL, FASCIST, HITLER }
enum class Policy { LIBERAL, FASCIST }
enum class Power { INVESTIGATE, SPECIAL_ELECTION, PEEK, EXECUTE }
enum class Phase { ROLES, NOMINATE, VOTE, PRESIDENT_DISCARD, CHANCELLOR_ENACT, VETO_RESPONSE, EXECUTIVE, SECRET_RESULT, FINISHED }
data class Seat(val id: Int, val name: String, val alive: Boolean)
sealed interface Observation {
    data class Election(val president: Int, val nominee: Int, val votes: Map<Int, Boolean>, val passed: Boolean): Observation
    data class Enacted(val president: Int, val nominee: Int?, val policy: Policy, val chaos: Boolean): Observation
    data class NotHitler(val seat: Int): Observation
}
data class PublicState(val seats: List<Seat>, val president: Int, val nominee: Int?, val liberal: Int, val fascist: Int, val tracker: Int, val phase: Phase, val power: Power?, val votes: Map<Int, Boolean>, val winner: Policy?, val reason: String?, val nextActor: Int?, val eligible: List<Int>, val vetoAvailable: Boolean, val drawCount: Int, val discardCount: Int, val events: List<String>, val observations: List<Observation> = emptyList())
data class PrivateView(val role: Role? = null, val allies: Map<Int, Role> = emptyMap(), val cards: List<Policy> = emptyList(), val loyalty: Policy? = null, val investigatedSeat: Int? = null)

/** Single-authority, in-memory game. Actor IDs are not authentication; only the trusted local UI calls this API. */
class Game(names: List<String>, private val rng: Random = SecureRandom().asKotlinRandom()) {
    init { require(names.size in 5..10); require(names.all { it.isNotBlank() && it.length <= 32 }); require(names.map { it.trim().lowercase() }.distinct().size == names.size) }
    private val n = names.size
    private val names = names.map { it.trim() }
    private val roles = (List(n - fascists(n) - 1) { Role.LIBERAL } + List(fascists(n)) { Role.FASCIST } + Role.HITLER).shuffled(rng)
    private val alive = names.indices.toMutableSet()
    private val deck = (List(6) { Policy.LIBERAL } + List(11) { Policy.FASCIST }).shuffled(rng).toMutableList()
    private val discard = mutableListOf<Policy>()
    private val hand = mutableListOf<Policy>()
    private val investigated = mutableSetOf<Int>()
    private val pendingVotes = linkedMapOf<Int, Boolean>()
    private var revealedVotes = emptyMap<Int, Boolean>()
    private var phase = Phase.ROLES
    private var roleCursor = 0
    private var president = rng.nextInt(n)
    private var nominee: Int? = null
    private var lastPresident: Int? = null
    private var lastChancellor: Int? = null
    private var specialAnchor: Int? = null
    private var liberal = 0
    private var fascist = 0
    private var tracker = 0
    private var power: Power? = null
    private var loyalty: Policy? = null
    private var investigatedSeat: Int? = null
    private val observations = mutableListOf<Observation>()
    private var vetoDenied = false
    private var winner: Policy? = null
    private var reason: String? = null
    private val events = mutableListOf<String>()
    companion object {
        fun fascists(n: Int): Int { require(n in 5..10); return (n - 3) / 2 }
        fun powerFor(n: Int, count: Int): Power? = when {
            count in 4..5 -> Power.EXECUTE
            count == 3 && n <= 6 -> Power.PEEK
            count == 3 && n >= 7 -> Power.SPECIAL_ELECTION
            count == 2 && n >= 7 -> Power.INVESTIGATE
            count == 1 && n >= 9 -> Power.INVESTIGATE
            else -> null
        }
    }
    private fun actor(): Int? = when (phase) {
        Phase.ROLES -> roleCursor
        Phase.NOMINATE, Phase.PRESIDENT_DISCARD, Phase.VETO_RESPONSE, Phase.EXECUTIVE, Phase.SECRET_RESULT -> president
        Phase.VOTE -> alive.sorted().firstOrNull { it !in pendingVotes }
        Phase.CHANCELLOR_ENACT -> nominee
        Phase.FINISHED -> null
    }
    private fun eligible(): List<Int> = alive.sorted().filter { it != president && it != lastChancellor && (alive.size <= 5 || it != lastPresident) }
    fun publicState(): PublicState = PublicState(names.mapIndexed { id, name -> Seat(id,name,id in alive) }, president, nominee, liberal, fascist, tracker, phase, power, revealedVotes.toMap(), winner, reason, actor(), if (phase == Phase.NOMINATE) eligible() else if (phase == Phase.EXECUTIVE && power != Power.PEEK) alive.sorted().filter { it != president && (power != Power.INVESTIGATE || it !in investigated) } else emptyList(), phase == Phase.CHANCELLOR_ENACT && fascist >= 5 && !vetoDenied, deck.size, discard.size, events.toList(), observations.map { if(it is Observation.Election) it.copy(votes=it.votes.toMap()) else it })
    private fun guard(id: Int, expected: Phase) { require(phase == expected && id == actor() && id in alive) { "Action not allowed" } }
    fun privateView(id: Int): PrivateView {
        require(id == actor() && id in alive) { "Private view not available" }
        return when (phase) {
            Phase.ROLES -> PrivateView(roles[id], if (roles[id] == Role.FASCIST || (roles[id] == Role.HITLER && n <= 6)) roles.indices.filter { it != id && roles[it] != Role.LIBERAL }.associateWith { roles[it] } else emptyMap())
            Phase.PRESIDENT_DISCARD, Phase.CHANCELLOR_ENACT -> PrivateView(cards=hand.toList())
            Phase.SECRET_RESULT -> if (power == Power.PEEK) PrivateView(cards=deck.take(3)) else PrivateView(loyalty=loyalty, investigatedSeat=investigatedSeat)
            else -> PrivateView()
        }
    }
    fun acknowledgeRole(id: Int) { guard(id, Phase.ROLES); roleCursor++; if (roleCursor == n) phase = Phase.NOMINATE }
    fun nominate(id: Int, target: Int) { guard(id, Phase.NOMINATE); require(target in eligible()); nominee=target; revealedVotes=emptyMap(); phase=Phase.VOTE }
    fun vote(id: Int, yes: Boolean) {
        guard(id, Phase.VOTE); pendingVotes[id]=yes
        if (pendingVotes.size != alive.size) return
        revealedVotes=pendingVotes.toMap(); val passed=pendingVotes.values.count { it } > alive.size/2; pendingVotes.clear()
        observations.add(Observation.Election(president,requireNotNull(nominee),revealedVotes.toMap(),passed))
        events.add("Government ${names[president]} / ${names[requireNotNull(nominee)]}: ${if(passed) "elected" else "rejected"} — " + revealedVotes.entries.joinToString { "${names[it.key]}: ${if(it.value) "Ja" else "Nein"}" })
        if (!passed) { failGovernment(); return }
        lastPresident=president; lastChancellor=nominee
        if (fascist >= 3 && roles[requireNotNull(nominee)] == Role.HITLER) { finish(Policy.FASCIST,"Hitler elected Chancellor"); return }
        if (fascist >= 3) { observations.add(Observation.NotHitler(requireNotNull(nominee))); events.add("${names[requireNotNull(nominee)]} is not Hitler") }
        refill(); repeat(3) { hand.add(deck.removeAt(0)) }; vetoDenied=false; phase=Phase.PRESIDENT_DISCARD
    }
    fun presidentDiscard(id: Int, index: Int) { guard(id,Phase.PRESIDENT_DISCARD); require(index in hand.indices); discard.add(hand.removeAt(index)); phase=Phase.CHANCELLOR_ENACT }
    fun enact(id: Int, index: Int) { guard(id,Phase.CHANCELLOR_ENACT); require(index in hand.indices); val chosen=hand.removeAt(index); discard.addAll(hand); hand.clear(); enactPolicy(chosen, false) }
    fun requestVeto(id: Int) { guard(id,Phase.CHANCELLOR_ENACT); require(fascist >= 5 && !vetoDenied); phase=Phase.VETO_RESPONSE }
    fun respondVeto(id: Int, accept: Boolean) { guard(id,Phase.VETO_RESPONSE); events.add(if(accept) "Veto accepted" else "Veto rejected"); if (!accept) { vetoDenied=true; phase=Phase.CHANCELLOR_ENACT } else { discard.addAll(hand); hand.clear(); failGovernment() } }
    private fun failGovernment() { tracker++; if (tracker == 3) { lastPresident=null; lastChancellor=null; refill(); enactPolicy(deck.removeAt(0),true) } else { refill(); nextRound() } }
    private fun enactPolicy(policy: Policy, chaos: Boolean) {
        observations.add(Observation.Enacted(president,nominee,policy,chaos))
        events.add("${if(chaos) "Chaos: " else "Government: "}$policy policy enacted"); tracker=0; if (policy==Policy.LIBERAL) liberal++ else fascist++
        if (liberal==5) { finish(Policy.LIBERAL,"Five Liberal policies"); return }; if (fascist==6) { finish(Policy.FASCIST,"Six Fascist policies"); return }
        refill(); power=if (policy==Policy.FASCIST && !chaos) powerFor(n,fascist) else null
        if (power == null) nextRound() else phase=Phase.EXECUTIVE
    }
    fun usePower(id: Int, target: Int? = null) {
        guard(id,Phase.EXECUTIVE)
        if (power != Power.PEEK) require(target != null && target in publicState().eligible) else require(target==null)
        when (power) {
            Power.PEEK -> { events.add("${names[id]} used policy peek"); phase=Phase.SECRET_RESULT }
            Power.INVESTIGATE -> { val t=requireNotNull(target); investigated.add(t); investigatedSeat=t; events.add("${names[id]} investigated ${names[t]}"); loyalty=if (roles[t]==Role.LIBERAL) Policy.LIBERAL else Policy.FASCIST; phase=Phase.SECRET_RESULT }
            Power.SPECIAL_ELECTION -> { events.add("${names[id]} called a special election for ${names[requireNotNull(target)]}"); specialAnchor=president; president=requireNotNull(target); nominee=null; power=null; phase=Phase.NOMINATE }
            Power.EXECUTE -> { val t=requireNotNull(target); alive.remove(t); events.add("${names[t]} was removed from the game"); if (roles[t]==Role.HITLER) finish(Policy.LIBERAL,"Hitler executed") else nextRound() }
            null -> error("No power")
        }
    }
    fun acknowledgeResult(id: Int) { guard(id,Phase.SECRET_RESULT); loyalty=null; investigatedSeat=null; nextRound() }
    private fun nextRound() { val anchor=specialAnchor ?: president; specialAnchor=null; president=(1..n).map { (anchor+it)%n }.first { it in alive }; nominee=null; power=null; phase=Phase.NOMINATE }
    private fun refill() { if (deck.size < 3) { deck.addAll(discard); discard.clear(); deck.shuffle(rng) } }
    private fun finish(side: Policy, why: String) { winner=side; reason=why; power=null; phase=Phase.FINISHED }
    fun revealFinalRoles(): Map<Int, Role> { require(phase==Phase.FINISHED); return roles.indices.associateWith { roles[it] } }
    internal fun conserved(): Boolean = deck.size+discard.size+hand.size+liberal+fascist==17 && deck.count { it==Policy.LIBERAL }+discard.count { it==Policy.LIBERAL }+hand.count { it==Policy.LIBERAL }+liberal==6
}
