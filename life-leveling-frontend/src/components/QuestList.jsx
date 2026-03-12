function QuestList({ quests, completeQuest }) {

    return (

        <div className="bg-gray-800 p-6 rounded-xl w-full mt-6">

            <h2 className="text-xl mb-4">
                Quests
            </h2>

            {quests.map(q => (

                <div
                    key={q.id}
                    className="flex justify-between items-center mb-2 bg-gray-700 p-2 rounded"
                >

                    <span>
                        {q.title}
                    </span>

                    <button
                        onClick={() => completeQuest(q.id)}
                        className="bg-green-500 px-3 py-1 rounded"
                    >
                        Done
                    </button>

                </div>

            ))}

        </div>

    )

}

export default QuestList