import { useEffect, useState } from "react"
import Confetti from "react-confetti"
import levelupSound from "../assets/sounds/levelup.mp3"

function LevelUpEffect({ show, level }) {

    const [visible, setVisible] = useState(false)

    useEffect(() => {

        if (show) {

            setVisible(true)

            const audio = new Audio(levelupSound)
            audio.volume = 0.6
            audio.play()

            setTimeout(() => {
                setVisible(false)
            }, 3000)

        }

    }, [show])

    if (!visible) return null

    return (

        <div className="fixed inset-0 flex items-center justify-center pointer-events-none z-50">

            <Confetti
                numberOfPieces={200}
                recycle={false}
                colors={[
                    "#a855f7",
                    "#9333ea",
                    "#c084fc",
                    "#22d3ee",
                    "#06b6d4"
                ]}
            />

            <div className="text-center animate-pulse">

                <div className="text-6xl font-bold text-purple-400 drop-shadow-[0_0_25px_#a855f7]">
                    LEVEL UP
                </div>

                <div className="text-3xl mt-4 text-cyan-300 drop-shadow-[0_0_15px_#22d3ee]">
                    Level {level}
                </div>

            </div>

        </div>

    )

}

export default LevelUpEffect