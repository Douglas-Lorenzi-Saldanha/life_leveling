function XPBar({ xp, nextLevelXp }) {

    const percentage = (xp / nextLevelXp) * 100

    return (

        <div className="w-full mt-4">

            <div className="flex justify-between text-sm mb-1 text-purple-300">
                <span>XP</span>
                <span>{xp} / {nextLevelXp}</span>
            </div>

            <div className="w-full bg-gray-800 h-4 rounded-full overflow-hidden">

                <div
                    className="h-4 bg-gradient-to-r from-purple-500 to-pink-500 shadow-[0_0_10px_#a855f7]"
                    style={{ width: `${percentage}%` }}
                />

            </div>

        </div>

    )

}

export default XPBar