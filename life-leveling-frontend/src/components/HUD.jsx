import XPBar from "./XPBar"
import HUDPanel from "./HUDPanel"

function HUD({ level, xp, nextLevelXp }) {

    return (

        <HUDPanel>

            <div className="text-center">

                <h1 className="text-3xl font-bold text-purple-400 tracking-widest">
                    STATUS
                </h1>

                <div className="mt-2 text-xl text-purple-300">
                    LEVEL {level}
                </div>

            </div>

            <XPBar xp={xp} nextLevelXp={nextLevelXp} />

        </HUDPanel>

    )

}

export default HUD