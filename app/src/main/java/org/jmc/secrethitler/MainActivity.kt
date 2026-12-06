package org.jmc.secrethitler

import android.os.Bundle
import java.security.SecureRandom
import kotlin.random.asKotlinRandom
import kotlinx.coroutines.delay
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    private var exposed by mutableStateOf(false)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setContent {
            MaterialTheme(colorScheme=darkColorScheme(primary=Color(0xFFE4BD82), secondary=Color(0xFF90C9E2), background=Color(0xFF171C22), surface=Color(0xFF222A32))) { GameScreen() }
        }
    }
    override fun onPause() { exposed=false; super.onPause() }
    @Composable private fun GameScreen() {
        var count by remember { mutableIntStateOf(5) }
        var names by remember { mutableStateOf(List(10) { "Player ${it+1}" }) }
        var aiCount by remember { mutableIntStateOf(4) }
        var difficulty by remember { mutableStateOf(Difficulty.NORMAL) }
        var table by remember { mutableStateOf<BotTable?>(null) }
        var game by remember { mutableStateOf<Game?>(null) }
        var revision by remember { mutableIntStateOf(0) }
        var confirmReset by remember { mutableStateOf(false) }
        var showHistory by remember { mutableStateOf(false) }
        val g=game
        val state=remember(g, revision) { g?.publicState() }
        val botTurn=table?.isBot(state?.nextActor)==true
        val discussion=remember(g,revision) { state?.let { table?.discussion(it) }.orEmpty() }
        LaunchedEffect(g,revision,confirmReset) {
            if(g!=null && botTurn && state?.phase!=Phase.NOMINATE && !confirmReset) {
                delay(350); if(table?.step(g)==true) { exposed=false; revision++ }
            }
        }
        fun act(action: () -> Unit) { action(); exposed=false; revision++ }
        Scaffold { inset -> Column(Modifier.fillMaxSize().padding(inset).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text("SECRET HITLER", style=MaterialTheme.typography.headlineMedium)
            Text("Unofficial • offline solo or pass-and-play • noncommercial")
            if (g==null || state==null) {
                Text("A social deduction game about resisting a fascist takeover. Play against AI or share this device privately between human turns.")
                Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) { OutlinedButton(onClick={count--; aiCount=aiCount.coerceAtMost(count-1)}, enabled=count>5) { Text("−") }; Text("$count players",Modifier.padding(top=12.dp)); OutlinedButton(onClick={val solo=aiCount==count-1; count++; if(solo) aiCount=count-1},enabled=count<10) { Text("+") } }
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) { OutlinedButton(onClick={aiCount=0}) { Text("All human") }; OutlinedButton(onClick={aiCount=count-1}) { Text("Solo") } }
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) { OutlinedButton(onClick={aiCount--},enabled=aiCount>0) { Text("−") }; Text("$aiCount AI / ${count-aiCount} human",Modifier.padding(top=12.dp)); OutlinedButton(onClick={aiCount++},enabled=aiCount<count-1) { Text("+") } }
                if(aiCount>0) { Text("AI difficulty"); Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) { Difficulty.entries.forEach { d -> FilterChip(selected=difficulty==d,onClick={difficulty=d},label={Text(d.name.lowercase().replaceFirstChar{it.uppercase()})}) } } }
                repeat(count-aiCount) { id -> OutlinedTextField(value=names[id],onValueChange={ v -> names=names.toMutableList().also { it[id]=v.take(32) } },label={Text("Seat ${id+1}")},singleLine=true,modifier=Modifier.fillMaxWidth()) }
                val aiNames=List(aiCount){ "AI ${it+1}" }
                val roster=names.take(count-aiCount)+aiNames
                val valid=roster.all { it.isNotBlank() } && roster.map { it.trim().lowercase() }.distinct().size==count
                Button(onClick={val rng=SecureRandom().asKotlinRandom(); table=BotTable((count-aiCount until count).associateWith { id -> Bot(id,Personality.entries[(id-count+aiCount)%Personality.entries.size],difficulty,SecureRandom().asKotlinRandom()) }); game=Game(roster,rng); showHistory=false; revision++; exposed=false},enabled=valid,modifier=Modifier.fillMaxWidth()) { Text("Deal secret roles") }
                Text("Original game: Mike Boxleiter, Tommy Maranges and Mac Schubert. secrethitler.com • CC BY-NC-SA 4.0. Adapted to Android; no official affiliation.")
                Text("This development build holds the match in memory only. Closing the app or process loss may end the game.")
            } else {
                fun name(id: Int?)=state.seats.firstOrNull { it.id==id }?.name ?: "—"
                @Composable fun action(label: String, run: () -> Unit) { Button(onClick={act(run)},modifier=Modifier.fillMaxWidth()) { Text(label) } }
                Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                    Text("Liberal policies ${state.liberal} / 5",color=Color(0xFF90C9E2)); LinearProgressIndicator(progress={state.liberal/5f},modifier=Modifier.fillMaxWidth(),color=Color(0xFF90C9E2))
                    Text("Fascist policies ${state.fascist} / 6",color=Color(0xFFF1A09B)); LinearProgressIndicator(progress={state.fascist/6f},modifier=Modifier.fillMaxWidth(),color=Color(0xFFF1A09B))
                    Text("Election tracker ${state.tracker} / 3 • Draw pile ${state.drawCount} • Discard ${state.discardCount}")
                    Text("President: ${name(state.president)} • Chancellor: ${name(state.nominee)}")
                    Text(state.seats.joinToString(" • ") { if(it.alive) it.name else "${it.name} (out)" })
                    if(state.votes.isNotEmpty()) Text("Last vote: "+state.votes.entries.joinToString(" • "){"${name(it.key)}: ${if(it.value) "Ja" else "Nein"}"})
                } }
                OutlinedButton(onClick={showHistory=!showHistory; exposed=false}) { Text(if(showHistory) "Hide public history" else "Public history") }
                if(showHistory) state.events.asReversed().forEach { Text(it,style=MaterialTheme.typography.bodySmall) }
                if(state.phase==Phase.FINISHED) {
                    Text("${state.winner} victory",style=MaterialTheme.typography.headlineMedium); Text(state.reason.orEmpty())
                    g.revealFinalRoles().forEach { (id,role) -> Text("${name(id)} — $role") }
                    action("New game") { game=null; table=null }
                } else {
                    val id=requireNotNull(state.nextActor)
                    Text(state.phase.name.replace('_',' '),style=MaterialTheme.typography.titleLarge)
                    if(state.phase==Phase.NOMINATE && discussion.isNotEmpty()) { Text("Table discussion",style=MaterialTheme.typography.titleMedium); discussion.forEach { Text(it) } }
                    if(botTurn) {
                        Text("${name(id)} is taking a turn…")
                        if(state.phase==Phase.NOMINATE) action("Continue to AI nomination") { table?.step(g) }
                    } else if (!exposed) { Text("Pass the device to ${name(id)}. Other players look away."); Button(onClick={exposed=true},modifier=Modifier.fillMaxWidth()) { Text("I am ${name(id)} — continue privately") } }
                    else {
                        val private=g.privateView(id)
                        Text("Private turn: ${name(id)}")
                        when(state.phase) {
                            Phase.ROLES -> { Text("Your role: ${private.role}",style=MaterialTheme.typography.headlineSmall); Text("Party: ${if(private.role==Role.LIBERAL) "Liberal" else "Fascist"}"); private.allies.forEach { (other,role) -> Text("${name(other)}: $role") }; action("Hide role and pass") { g.acknowledgeRole(id) } }
                            Phase.NOMINATE -> { Text("Discuss before nominating a Chancellor."); state.eligible.forEach { t -> action("Nominate ${name(t)}") { g.nominate(id,t) } } }
                            Phase.VOTE -> { Text("Vote on ${name(state.president)} and ${name(state.nominee)}. Ballots remain hidden until all have voted."); action("Ja — approve") { g.vote(id,true) }; action("Nein — reject") { g.vote(id,false) } }
                            Phase.PRESIDENT_DISCARD -> { Text("Discard one card privately. No signaling or discussion during legislation."); private.cards.forEachIndexed { i,p -> action("Discard ${i+1}: $p") { g.presidentDiscard(id,i) } } }
                            Phase.CHANCELLOR_ENACT -> { Text("Choose the policy to enact."); private.cards.forEachIndexed { i,p -> action("Enact ${i+1}: $p") { g.enact(id,i) } }; if(state.vetoAvailable) action("Request veto") { g.requestVeto(id) } }
                            Phase.VETO_RESPONSE -> { Text("Chancellor requests a veto."); action("Accept veto") { g.respondVeto(id,true) }; action("Reject veto") { g.respondVeto(id,false) } }
                            Phase.EXECUTIVE -> { Text("Mandatory power: ${state.power}"); if(state.power==Power.PEEK) action("Peek privately") { g.usePower(id) } else state.eligible.forEach { t -> action("${state.power}: ${name(t)}") { g.usePower(id,t) } } }
                            Phase.SECRET_RESULT -> { private.loyalty?.let { Text("Party membership: $it") }; if(private.cards.isNotEmpty()) Text("Top cards (in order): ${private.cards.joinToString()}"); action("Hide result and continue") { g.acknowledgeResult(id) } }
                            Phase.FINISHED -> Unit
                        }
                        OutlinedButton(onClick={exposed=false}) { Text("Hide private screen") }
                    }
                    OutlinedButton(onClick={exposed=false; confirmReset=true}) { Text("End match") }
                }
            }
        } }
        if(confirmReset) AlertDialog(onDismissRequest={confirmReset=false},title={Text("End this match?")},text={Text("All current progress will be lost.")},confirmButton={TextButton(onClick={game=null; table=null; exposed=false; confirmReset=false; revision++}) {Text("End match")}},dismissButton={TextButton(onClick={confirmReset=false}){Text("Cancel")}})
    }
}
