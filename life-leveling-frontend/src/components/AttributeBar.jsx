function AttributeBar({ label, value }) {

    const percentage = (value / 20) * 100

    return (

        <div className="w-full mb-4">

            <div className="flex justify-between mb-1 text-purple-300">
                <span>{label}</span>
                <span>{value}/20</span>
            </div>

            <div className="w-full bg-gray-800 h-3 rounded-full overflow-hidden">

                <div
                    className="h-3 bg-gradient-to-r from-cyan-400 to-purple-500 shadow-[0_0_10px_#22d3ee]"
                    style={{ width: `${percentage}%` }}
                />

            </div>

        </div>

    )

}

export default AttributeBar