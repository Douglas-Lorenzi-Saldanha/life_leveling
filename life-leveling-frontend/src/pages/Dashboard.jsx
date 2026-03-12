import { useState } from "react"
import HUD from "../components/HUD"
import AttributeBar from "../components/AttributeBar"
import QuestList from "../components/QuestList"
import { quests as initialQuests } from "../data/quests"
import LevelUpEffect from "../components/LevelUpEffect"

function Dashboard() {

    const [level, setLevel] = useState(1)
    const [xp, setXp] = useState(0)
    const [quests, setQuests] = useState(initialQuests)
    const [showLevelUp, setShowLevelUp] = useState(false)

    const nextLevelXp = 100

    const completeQuest = (id) => {

        const quest = quests.find(q => q.id === id)

        if (!quest || quest.completed) return

        let newXp = xp + quest.xp
        let newLevel = level

        if (newXp >= nextLevelXp) {

            newXp = newXp - nextLevelXp
            newLevel += 1

            setShowLevelUp(true)

        }

        setLevel(newLevel)
        setXp(newXp)

        setQuests(
            quests.map(q =>
                q.id === id ? { ...q, completed: true } : q
            )
        )

    }

    return (


        <div className="min-h-screen bg-gradient-to-b from-black via-gray-900 to-black text-white p-10 flex flex-col items-center gap-6">

            <LevelUpEffect show={showLevelUp} level={level} />

            <HUD
                level={level}
                xp={xp}
                nextLevelXp={nextLevelXp}
            />

            <div className="mt-6">

                <AttributeBar label="Strength" value={5} />
                <AttributeBar label="Endurance" value={3} />

            </div>

            <QuestList
                quests={quests}
                completeQuest={completeQuest}
            />

        </div>

    )
}

export default Dashboard